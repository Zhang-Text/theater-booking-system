# 剧院票务管理系统（Theater Booking System）

```bash
git clone https://github.com/Zhang-Text/theater-booking-system.git
```

一个前后端分离的剧院在线购票系统，包含**观众购票端**与**运营管理后台**两套界面。
后端基于 SpringBoot + MyBatis-Plus，实现 JWT 鉴权、RBAC 权限模型、选座下单、三层防超卖、订单快照与超时释放；前端使用 Vue3 + Element Plus。

---

## 一、技术栈

| 层次 | 技术选型 |
|---|---|
| 后端框架 | SpringBoot 2.7.18 |
| ORM | MyBatis-Plus 3.5.3 |
| 数据库 | MySQL 8.0 |
| 认证 | JWT（jjwt 0.9.1）+ 自定义拦截器 |
| 密码加密 | BCrypt（spring-security-crypto） |
| 定时任务 | Spring `@Scheduled` |
| 前端框架 | Vue 3.4 + Vite 5 |
| UI 组件 | Element Plus 2.7 |
| 状态管理 | Pinia |
| 路由 | Vue Router 4 |
| HTTP | Axios（统一封装 Token 与错误处理） |

---

## 二、功能清单

### 观众端

- 剧目浏览：分类筛选、关键词搜索、分页
- 剧目详情：剧情简介、主演、在售场次列表（按日期分组）
- 在线选座：可视化座位图，可售 / 锁定 / 已售三态区分，最多选 6 座
- 下单支付：下单锁座 → 15 分钟内支付 → 座位转为已售
- 我的订单：按状态筛选、倒计时提示、取消订单、自助退票（开演前 2 小时）、订单详情含退款记录
- 个人中心：查看资料与消费统计、修改昵称 / 手机 / 邮箱、上传头像、修改密码
- 用户注册 / 登录

### 管理后台

- 控制台：今日订单 / 销售额 / 用户数 / 剧目数，近 7 天销售趋势，热销剧目 Top5
- 剧目管理：增删改查、上下架、海报图片上传
- 演出厅管理：增删改查、启用/停用，行列数决定座位数，已排过场次的厅禁止改行列
- 场次管理：排期、调价、停售，新增场次自动生成整场座位，同厅时段冲突会被拦截
- 订单管理：全量查询、订单详情、代客退票（不受开演前 2 小时限制）、退款记录查询
- 用户管理：增删改查、分配角色、重置密码、禁用账号
- 角色权限：RBAC 权限分配（菜单 + 按钮两级）

---

## 三、系统架构

```mermaid
flowchart LR
    A[Vue3 前端<br/>用户端 / 管理端] -->|Axios + JWT| B[Nginx / Vite Proxy]
    B --> C[SpringBoot 应用]
    C --> D[AuthInterceptor<br/>登录鉴权]
    D --> E[PermissionInterceptor<br/>RBAC 权限校验]
    E --> F[Controller]
    F --> G[Service 业务层]
    G --> H[MyBatis-Plus Mapper]
    H --> I[(MySQL 8.0)]
    G --> J[OrderTimeoutTask<br/>超时订单扫描]
    J --> I
```

请求处理链路：

```
请求 → CORS → AuthInterceptor（解析 JWT、加载用户权限到 ThreadLocal）
     → PermissionInterceptor（读 @RequirePermission 注解，比对权限码）
     → Controller → Service（事务） → Mapper → MySQL
```

---

## 四、数据库设计

### 表清单（共 11 张）

**RBAC 权限模型（5 张）**

| 表名 | 说明 |
|---|---|
| `sys_user` | 用户表，密码 BCrypt 存储，逻辑删除 |
| `sys_role` | 角色表：SUPER_ADMIN / ADMIN / USER |
| `sys_permission` | 权限表，`perm_code` 形如 `play:add` |
| `sys_user_role` | 用户-角色关联（联合主键） |
| `sys_role_permission` | 角色-权限关联（联合主键） |

**业务表（6 张）**

| 表名 | 说明 |
|---|---|
| `theater_hall` | 演出厅，记录行数、列数 |
| `theater_play` | 剧目 |
| `theater_session` | 场次（剧目 + 厅 + 时间 + 票价），含 `sold_seats` 售卖计数 |
| `theater_session_seat` | **场次座位表，防超卖核心**，唯一索引 `(session_id, seat_row, seat_col)` |
| `theater_order` | 订单，含剧目名 / 场次时间 / 座位 / 单价的**反范式快照** |
| `theater_refund` | 退款记录，唯一索引 `order_id` 防重复退款，记单号 / 金额 / 类型 / 原因 / 操作人 |

### 关键设计说明

**1. 为什么订单要做快照？**

订单是交易凭证。剧目改名、场次调价之后，历史订单必须保持下单时的原样，否则用户翻旧订单会看到"我花 180 买的票怎么变成 380 了"。
所以 `play_title`、`hall_name`、`session_time`、`seat_labels`、`unit_price` 这些字段在下单瞬间抄一份，**约定只写不更新**。

**2. 为什么要有 `theater_session_seat` 这张表，而不是只用一个剩余数量？**

因为剧院是**对号入座**，不是"还剩 50 张"这种库存。
每个场次开售时按演出厅的行列数生成实体座位行，每个座位有自己的状态（可售/锁定/已售）。
这样才能做到"3 排 5 座已售、3 排 6 座可售"，也才能让唯一索引真正发挥作用。

**3. 索引设计**

| 索引 | 作用 |
|---|---|
| `uk_session_seat(session_id, seat_row, seat_col)` | 兜底防重复，同一场次同一座位只允许一行 |
| `idx_session_status(session_id, status)` | 选座页按场次 + 状态查座位 |
| `idx_status_expire(status, expire_time)` | 定时任务扫超时订单 |
| `uk_username` / `uk_role_code` / `uk_perm_code` | 业务唯一约束 |
| `uk_order_no` | 订单号业务唯一 |

---

## 五、核心技术实现

### 1. 防超卖：三层防护

这是本项目最核心的技术点。**任何单独一层都不够**，必须三层叠加。

**第一层：场次余票的原子扣减**

```sql
UPDATE theater_session
SET sold_seats = sold_seats + #{count}
WHERE id = #{sessionId}
  AND sold_seats + #{count} <= total_seats
  AND status = 1
```

把「判断余票够不够」和「扣减」合成一条 SQL。影响行数为 0 就说明余票不足，直接抛异常。
如果写成「先 SELECT 判断，再 UPDATE」，两个并发请求会同时读到"还剩 1 张"，然后都扣成功 —— 这就是超卖。

**第二层：座位行的条件更新**

```sql
UPDATE theater_session_seat
SET status = 1, order_id = #{orderId}, lock_expire_time = #{expireTime}
WHERE id = #{seatId} AND status = 0
```

MySQL 的行锁保证同一座位上的并发 UPDATE 串行执行，只有第一个事务能把 `status` 从 0 改成 1。
这就是「乐观锁 / 条件更新」，不需要 `SELECT ... FOR UPDATE`。

**第三层：数据库唯一索引兜底**

```sql
UNIQUE KEY uk_session_seat (session_id, seat_row, seat_col)
```

前两层如果有代码 bug 漏过去了，唯一索引会直接拒绝重复数据 —— 数据库是最后一道防线。

**并发验证结果**：10 个线程同时抢同一座位，只有 1 单成功，其余 9 单返回业务失败。

**超时释放**：下单后座位锁定 15 分钟（`expire_time`），定时任务每 10 秒扫描超时未支付订单，取消订单并把座位退回可售、归还余票。另有每 5 分钟一次的任务，把演出已结束的已支付订单流转为「已完成」（状态 1 → 3）。

---

### 2. RBAC 权限模型

**模型**：用户 —(多对多)— 角色 —(多对多)— 权限。

**落地方式**：

```java
@PostMapping("/admin/plays")
@RequirePermission("play:add")
public Result<Void> create(@RequestBody TheaterPlay play) { ... }
```

`PermissionInterceptor` 通过 `HandlerMethod` 读到方法上的注解，取出权限码，比对当前登录用户的权限集合。

**为什么用 Interceptor 而不是 Filter？**

Filter 运行在 DispatcherServlet 之前，**拿不到 HandlerMethod**，也就读不到方法上的注解。
Interceptor 能拿到 HandlerMethod，才能知道"这个接口需要什么权限"。
（AOP 也能做到，但拦截器更贴近 Web 层，异常处理链路更短。）

**超级管理员**：拥有 `SUPER_ADMIN` 角色的账号直接放行，避免权限配置出错把自己锁死。
同时**禁止修改超管的权限**，防止误操作。

---

### 3. 垂直越权 vs 水平越权（两个不同的问题）

| 类型 | 场景 | 防护手段 |
|---|---|---|
| **垂直越权** | 普通用户调用管理员接口 | RBAC 权限码拦截，返回 403 |
| **水平越权** | 用户 A 改 URL 查看用户 B 的订单 | 业务层校验数据归属，返回 403 |

**关键认知**：RBAC 只能解决"你有没有这个功能"，解决不了"这条数据是不是你的"。
用户 A 确实有「查看订单」的权限，所以 RBAC 完全挡不住他改订单 ID 去查 B 的订单。

因此所有涉及"我的数据"的接口都做了两件事：

1. **接口不接收 userId 参数**，一律从 JWT 解析（`LoginUser.currentUserId()`），前端根本没有机会传别人的 ID
2. **详情类接口校验归属**：

```java
if (!order.getUserId().equals(currentUserId)) {
    throw BusinessException.forbidden("无权查看该订单");
}
```

**ThreadLocal 清理**：`AuthInterceptor.afterCompletion` 里必须 `LoginUser.clear()`。
不清理的话，Tomcat 线程池复用线程时会把上一个请求的用户身份带给下一个请求 —— 这是非常典型的越权漏洞来源。

---

### 4. JWT 鉴权

- Token 只放 `userId`、`username`，**绝不放密码等敏感信息**（JWT 的 payload 只是 Base64，任何人都能解开看）
- 服务端无状态，天然支持多实例部署
- 已知局限：签发后无法主动作废，除非引入 Redis 黑名单

---

### 5. 其它工程细节

| 问题 | 处理方式 |
|---|---|
| 参数校验 | `@Valid` + 全局异常处理器，统一返回 400 + 具体字段提示 |
| 统一响应 | 所有接口返回 `{code, message, data}`：400 校验失败、401 未登录、403 无权限、409 状态冲突、500 服务端异常 |
| 密码安全 | BCrypt 自带随机盐，比 MD5 加盐更抗彩虹表 |
| 登录提示 | 用户名不存在和密码错误返回同一句话，防止账号枚举 |
| 逻辑删除 | MyBatis-Plus `@TableLogic`，剧目和用户可恢复 |
| 分页保护 | 单页最大 500 条，防止 `pageSize=999999` 拖垮数据库 |
| N+1 查询 | 剧目列表用标量子查询一次带出最低票价/最近场次，避免循环查库 |
| 删除保护 | 存在任何场次（含停售）的剧目不能删；有订单的场次不能删，只能停售 |

### 6. 海报上传

存储方案选的是**本地磁盘 + 静态资源映射**，不依赖对象存储账号，clone 下来就能跑。

链路：`el-upload`（自定义 `http-request`，复用带 token 的 axios 实例）→ `POST /upload/poster` → 落盘 `uploads/202612/uuid.jpg` → 返回 `/files/202612/uuid.jpg` → 页面 `<img src="/api/files/...">`。

上传是最容易被写漏鉴权的地方，所以做了四道校验：

| 层次 | 做法 |
|---|---|
| 登录 | `AuthInterceptor` 拦住未登录请求 |
| 权限 | `@RequirePermission("play:add")`，普通购票用户传文件返回 403 |
| 文件类型 | 后缀白名单（jpg/jpeg/png/webp/gif）+ Content-Type 双校验，拒绝 txt / jsp / php |
| 文件名 | 后端用 UUID 重新生成，不信任前端传来的原始名，杜绝 `../../` 路径穿越 |

两个实现细节：

- 相对路径直接 `transferTo` 会以容器临时目录为基准，必须传 `getAbsoluteFile()`，否则文件存到意想不到的地方；
- 静态资源目录不能手拼 `"file:" + path`，Windows 下的盘符和空格会 404，要用 `Paths.get(path).toUri()` 转成 `file:///D:/.../uploads/`。

同一套落盘逻辑也复用在头像上传（`POST /upload/avatar`）上，区别只有权限：海报要 `play:add`，头像登录即可。

### 7. 个人中心与改密码

三个接口都**不接受 userId 参数**，用户 ID 一律从 JWT 里取 —— 路径里没有 id，前端就没机会改别人的资料，这是防水平越权最省事的一种做法。

```text
GET  /auth/profile    查看资料（累计购票数、累计消费用 SQL 聚合，不把整表捞进内存）
PUT  /auth/profile    改昵称 / 手机 / 邮箱 / 头像
PUT  /auth/password   改密码
```

改资料时只更新白名单里的字段。`SysUser` 上还有 `status`、`username`、角色关联，一旦允许前端透传就是漏洞：改 `status` 能自己解禁被封账号，改角色能给自己加管理员。测试里专门有一条用例往请求体里塞 `status: 0` 和 `roles: ["SUPER_ADMIN"]`，验证后端会忽略。

改密码的三条校验：旧密码必须对（否则 token 泄露等于账号被接管）、两次新密码一致、新旧密码不能相同。

**遗留说明**：JWT 是无状态的，服务端没有会话可销毁，改完密码后旧 token 在过期前理论上仍有效。本项目的处理是前端收到成功响应后主动清 token 并跳登录页；要做严格失效得引入 Redis 存 token 版本号或黑名单。

### 8. 退款为什么要单独建表

只在订单表上加一个 `refunded` 标记不够：

| 问题 | 只有状态字段 | 有退款流水 |
|---|---|---|
| 什么时候退的 | 不知道 | `create_time` |
| 退了多少钱 | 只能从订单金额猜，有优惠就对不上 | `amount` 独立记录 |
| 谁操作的、为什么退 | 查不到 | `operator` / `reason` / `refund_type` |
| 财务对账 | 按订单状态捞不出流水 | 按 `refund_no` 直接查 |
| 部分退款 / 失败重试 | 一个字段表达不了多笔 | 一单多流水，表结构已留好 |

落地时有三个关键点：

1. **唯一索引 `uk_order_id`**：一笔订单只允许一条退款记录，这是防重复退款的最后一道闸。业务层先查一次只为给出友好提示，真正的兜底在数据库。
2. **退票与写流水在同一个事务**：`closeOrder`（关单 + 释放座位 + 回补余票）和 `insert refund` 要么全成功要么全回滚，不会出现「座位放出去了但没记退款」的对不上账。
3. **两个入口，规则不同**：

| 入口 | 权限 | 时间限制 | 退款类型 |
|---|---|---|---|
| `POST /orders/{id}/refund` | 登录 + 只能退自己的 | 开演前 120 分钟（`theater.order.refund-cutoff-minutes` 可配） | 1 用户自助 |
| `POST /orders/admin/{id}/refund` | `order:refund` | 仅要求未开演 | 2 管理员代退 |

用户自助限制「开演前 2 小时」是真实剧院的做法：临近开演的票卖不出去，放开退等于白亏一张票；现场突发情况由管理员代退兜底。前端只负责隐藏按钮，真正的拦截在后端，改 JS 也退不掉。

### 9. 接口文档（Knife4j）

启动后访问 **http://localhost:8080/api/doc.html**（注意带 context-path `/api`）。

- 每个控制器加了 `@Tag` 分组，共 9 个模块、47 个接口操作
- 按「前台购票 / 后台管理 / 全部接口」拆成 3 个分组，演示时不用在一堆 admin 接口里找购票接口
- 配置了 Bearer 安全方案，点右上角 Authorize 填一次 token，之后所有接口都能直接调试

踩到一个不明显的坑：Knife4j 4.4.0 的 `Knife4jOpenApiCustomizer` 会对每个分组取 `packagesToScan` 后做 `flatMap(List::stream)`，若分组只配了 `pathsToMatch` 而没配 `packagesToScan`，该字段为 null 直接 NPE，表现为 `/v3/api-docs` 报 500、文档页空白。给每个 `GroupedOpenApi` 补上 `.packagesToScan("com.theater.controller")` 即可。

---

## 六、快速开始

### 环境要求

| 组件 | 版本 |
|---|---|
| JDK | 1.8+ |
| Maven | 3.6+ |
| MySQL | 8.0+ |
| Node.js | 16+（推荐 18/20） |

### 1. 导入数据库

```bash
# 进入 sql 目录
cd sql

# 一条脚本完成建库建表 + 初始化数据（约 66 个场次、9240 个座位、1800+ 条订单）
mysql -uroot -p < theater_db.sql
```

**Windows 下如果 `mysql` 命令不在 PATH**，用完整路径：

```cmd
"D:\Mysql\mysql\bin\mysql.exe" -uroot -p --default-character-set=utf8mb4 < theater_db.sql
```

> 注意：脚本会删除并重建 `theater_db`，已有数据的环境请先备份。
> Windows 命令行直接执行含中文的 SQL 时，务必加 `--default-character-set=utf8mb4`，否则会出现乱码。

### 2. 修改数据库配置

编辑 `theater-backend/src/main/resources/application.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/theater_db?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: root
    password: 你的密码        # ← 改成自己的
```

### 3. 启动后端

```bash
cd theater-backend
mvn clean package -DskipTests
java -jar target/theater-backend-1.0.0.jar
```

看到下面的输出就成功了：

```
==============================================
  剧院票务管理系统 后端启动成功
  接口地址: http://localhost:8080/api
==============================================
```

也可以直接用 IDE 运行 `TheaterApplication.java`。

> 上传的海报存在 `theater-backend/uploads/`（首次上传时自动创建，已加入 `.gitignore`）。
> 想换目录就设环境变量 `UPLOAD_PATH=D:/data/uploads`，或改 `application.yml` 里的 `theater.upload.path`。

接口文档（Knife4j）：<http://localhost:8080/api/doc.html>，带 `context-path`，别漏了 `/api`。
右上角 Authorize 填入 `/auth/login` 返回的 token，就能在页面上直接调需要登录的接口。

### 4. 启动前端

```bash
cd theater-frontend
npm install
npm run dev
```

浏览器访问 <http://localhost:5173>

> 前端已配置代理，`/api` 开头的请求会转发到 `http://localhost:8080`，不需要额外处理跨域。

### 5. 生产构建

```bash
cd theater-frontend
npm run build
# 产物在 dist/ 目录，交给 Nginx 托管即可
```

Nginx 参考配置：

```nginx
server {
    listen 80;
    server_name your-domain.com;
    root /var/www/theater/dist;
    index index.html;

    # 前端路由使用 history 模式，找不到文件时回退到 index.html
    location / {
        try_files $uri $uri/ /index.html;
    }

    location /api/ {
        proxy_pass http://127.0.0.1:8080/api/;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
    }
}
```

---

## 七、演示账号

| 账号 | 密码 | 角色 | 权限范围 |
|---|---|---|---|
| `admin` | `123456` | 超级管理员 | 全部权限，含用户管理与角色分配 |
| `manager` | `123456` | 普通管理员 | 剧目 / 场次 / 订单管理，无用户与角色权限 |
| `user` | `123456` | 普通用户 | 仅前台购票与查看自己的订单 |

> 可以用 `manager` 登录后访问「用户管理」，会看到 403 —— 这就是垂直越权被拦截的效果。

---

## 八、接口一览

统一前缀 `/api`，响应格式 `{ code, message, data }`。

### 认证

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| POST | `/auth/login` | 登录 | 公开 |
| POST | `/auth/register` | 注册 | 公开 |
| GET | `/auth/info` | 当前用户信息 | 登录 |
| POST | `/auth/logout` | 退出 | 登录 |
| GET | `/auth/profile` | 个人中心资料（含消费统计） | 登录 |
| PUT | `/auth/profile` | 修改昵称 / 手机 / 邮箱 / 头像 | 登录 |
| PUT | `/auth/password` | 修改密码 | 登录 |

### 剧目

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| GET | `/plays` | 剧目列表 | 公开 |
| GET | `/plays/{id}` | 剧目详情 | 公开 |
| GET | `/admin/plays` | 后台列表（含下架） | `play:list` |
| POST | `/admin/plays` | 新增 | `play:add` |
| PUT | `/admin/plays/{id}` | 修改 | `play:edit` |
| DELETE | `/admin/plays/{id}` | 删除 | `play:delete` |

### 文件上传

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| POST | `/upload/poster` | 上传剧目海报（multipart，字段名 `file`） | `play:add` |
| POST | `/upload/avatar` | 上传头像（同一套校验，登录即可） | 登录 |

返回的相对路径（如 `/files/202612/9f8c...jpg`）直接存进 `theater_play.poster`，
图片本身由静态资源映射 `/files/**` 提供，游客可见，不需要带 token。

### 演出厅

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| GET | `/halls` | 前台下拉（只返回启用中的厅） | 公开 |
| GET | `/admin/halls` | 后台列表（含停用，带总座位数与已排场次） | `hall:list` |
| POST | `/admin/halls` | 新增演出厅 | `hall:add` |
| PUT | `/admin/halls/{id}` | 修改（已排过场次的厅不允许改行列数） | `hall:edit` |
| DELETE | `/admin/halls/{id}` | 删除（有场次时拒绝，提示改为停用） | `hall:delete` |

### 场次 / 座位

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| GET | `/sessions` | 场次列表 | 公开 |
| GET | `/sessions/{id}` | 场次详情 | 公开 |
| GET | `/sessions/{id}/seats` | 座位图 | 公开 |
| GET | `/halls` | 演出厅列表 | 公开 |
| GET | `/admin/sessions` | 后台场次列表 | `session:list` |
| POST | `/admin/sessions` | 新增（自动生成座位） | `session:add` |
| PUT | `/admin/sessions/{id}` | 修改 | `session:edit` |
| DELETE | `/admin/sessions/{id}` | 删除 | `session:delete` |

### 订单

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| POST | `/orders` | 选座下单 | 登录 |
| GET | `/orders/my` | 我的订单 | 登录 |
| GET | `/orders/{id}` | 订单详情 | 登录（校验归属） |
| POST | `/orders/{id}/pay` | 支付 | 登录（校验归属） |
| DELETE | `/orders/{id}` | 取消订单 | 登录（校验归属） |
| POST | `/orders/{id}/refund` | 自助退票（开演前 2 小时） | 登录（校验归属） |
| GET | `/orders/admin/list` | 全部订单 | `order:list` |
| GET | `/orders/admin/refunds` | 退款记录 | `order:list` |
| POST | `/orders/admin/{id}/refund` | 代客退票 | `order:refund` |

### 用户 / 角色 / 统计

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| GET/POST/PUT/DELETE | `/admin/users` | 用户管理 | `user:*` |
| POST | `/admin/users/{id}/reset-password` | 重置密码 | `user:reset` |
| GET | `/admin/roles` | 角色列表 | `role:list` |
| GET | `/admin/permissions` | 全部权限 | `role:list` |
| POST | `/admin/roles/assign` | 分配权限 | `role:assign` |
| GET | `/admin/stat/overview` | 控制台统计 | `stat:view` |

---

## 九、项目结构

```
theater-system/
├── sql/
│   └── theater_db.sql           # 完整数据库脚本（建库建表 12 张表 + 初始化数据）
│
├── theater-backend/
│   ├── pom.xml
│   ├── uploads/                  # 上传的海报与头像（运行时自动创建，已 gitignore）
│   └── src/main/
│       ├── java/com/theater/
│       │   ├── TheaterApplication.java
│       │   ├── annotation/       # @RequirePermission
│       │   ├── common/           # Result / PageResult / 全局异常
│       │   ├── config/           # MyBatis-Plus、跨域、拦截器、静态资源映射、Knife4j
│       │   ├── controller/       # 9 个控制器（含文件上传、演出厅、个人中心）
│       │   ├── dto/              # 请求参数对象
│       │   ├── entity/           # 9 个实体（含退款记录）
│       │   ├── mapper/           # MyBatis-Plus Mapper（含关键 SQL）
│       │   ├── security/         # JWT / LoginUser / 两个拦截器
│       │   ├── service/          # 业务逻辑（订单防超卖在这里）
│       │   ├── task/             # 超时订单定时任务
│       │   └── vo/               # 返回视图对象
│       └── resources/application.yml
│
└── theater-frontend/
    ├── vite.config.js            # 含 /api 代理配置
    └── src/
        ├── api/                  # Axios 封装 + 接口定义
        ├── layouts/              # 用户端 / 管理端布局
        ├── router/               # 路由 + 登录/权限守卫
        ├── store/                # Pinia 用户状态
        ├── utils/                # 图片地址拼接等工具
        └── views/                # 页面（含 admin 子目录）
```

---

## 十、测试

### 10.1 全链路接口测试（33 项）

```bash
cd theater-backend
python test_api.py
```

覆盖内容：

- 三种角色登录、错误密码拦截、未登录 401
- 游客浏览剧目 / 场次 / 座位图
- 下单 → 支付 → 查询全链路
- **垂直越权**：普通用户 / 普通管理员访问后台接口 → 403
- **水平越权**：用户 A 查看 / 取消用户 B 的订单 → 403
- **并发抢座**：10 线程抢同一座位，只有 1 单成功
- 跨场次座位注入、空座位列表等异常参数校验
- 注册流程（含测试账号自动清理）、后台统计

实测结果：

```
测试结果：通过 33 项，失败 0 项
```

### 10.2 缺陷回归测试（25 项）

针对「退票不释放座位」「超时支付假取消」等已修缺陷的专项回归，
需要本机 `mysql` 客户端来构造超时订单（找不到时自动跳过该用例）：

```bash
cd theater-backend
MYSQL_BIN="D:/Mysql/mysql/bin/mysql.exe" python test_fixes.py
```

覆盖内容：

- 游客访问场次详情不再 401
- 普通管理员可查看订单详情（此前只有超管能看）
- **退票真正释放座位并回补余票**
- **超时支付时订单被真正取消、座位立即释放**（此前抛异常导致事务回滚）
- 并发抢座失败返回 409 冲突码（不再混用 500）
- 换演出厅后座位图重建、总座位数同步
- 剧目存在停售场次时不允许删除（避免孤儿场次）

```
回归测试结果：通过 25 项，失败 0 项
```

### 10.3 个人中心与退票测试（44 项）

```bash
cd theater-backend
python test_profile_refund.py
```

覆盖内容：

- **个人中心**：未登录拦截、资料读取、手机号 / 邮箱格式校验、正常修改
- **越权字段**：请求体里塞 `status: 0`、`roles: ["SUPER_ADMIN"]`、`username`，验证后端全部忽略
- **改密码**：原密码错误 / 两次不一致 / 新旧相同 / 长度不足四类校验，改完新密码可登录、旧密码失效，测试结束自动还原为 123456
- **头像上传**：未登录 401、普通用户可上传、非图片被拒、普通用户上传海报仍 403（权限边界没放宽）
- **自助退票**：待支付不能退（409）、不能退别人的订单（403）、正常退票后座位回补、重复退票被拦（409）
- **退款记录**：订单详情带出流水、后台可查可过滤、普通用户查后台记录 403
- **数据一致性**：库中该订单的座位占用已清零

```
测试结果：通过 44 项，失败 0 项
```

### 10.4 已修复的历史缺陷

| 级别 | 问题 | 影响 | 修复方式 |
|---|---|---|---|
| P0 | 退票后座位仍是「已售」、余票不回补 | 座位永久锁死，越退票余票越少 | 释放条件由 `status=1` 改为 `status IN (1,2)` |
| P0 | 支付时发现订单超时，「已取消」消息发出但事务回滚 | 库里仍是待支付，座位靠定时任务兜底 | 新增 `OrderExpiredException` + `noRollbackFor`，取消动作照常提交 |
| P0 | 场次换厅不重建座位 | 总座位数与座位图不一致，产生脏数据 | 无人占座时删除旧座位并按新厅重建；有人占座则拒绝 |
| P0 | 剧目下架后，它的场次仍出现在前台且可正常下单 | 「下架」形同虚设，买家拿旧链接照样买票 | 前台场次查询增加 `p.status=1 AND p.deleted=0`；剧目详情、座位图、下单三处分别校验剧目状态 |
| P0 | 同一个演出厅同一时段可以排多个场次 | 19:00 演到 21:30，20:00 还能再排一场 | 新增区间重叠校验（`start < other.end AND end > other.start`），新增/修改场次都会拦截，停售场次不参与 |
| P1 | 普通管理员看任意订单详情被 403 | 后台订单详情不可用 | 由 `isSuperAdmin()` 改为按 `order:list` 权限判断 |
| P1 | 游客访问 `/sessions/{id}` 返回 401 | 公开接口被鉴权拦截器挡住 | 拦截器放行 `/sessions/*` |
| P1 | 并发冲突返回业务码 500 | 与「系统错误」无法区分 | 新增 409 冲突码，抢座/余票不足统一使用 |
| P1 | 订单永远不进入「已完成」 | 前台「已完成」标签页永远为空 | 新增定时任务，按 `session.end_time` 流转 1→3 |
| P2 | 订单号「秒级时间 + 4 位随机」有撞号风险 | 并发下偶发唯一索引报错 | 改为毫秒时间戳 + 进程内原子序号 |
| P2 | 剧目只校验在售场次即可删除 | 留下指向已删剧目的孤儿场次 | 改为存在任何场次（含停售）都拒绝删除 |
| P2 | 唯一索引冲突/参数格式错误落到「系统繁忙」 | 用户看不懂 | 全局异常处理器补 `DuplicateKeyException` 等分支 |
| P2 | 后台统计把全部已支付订单读进内存累加 | 订单量大时内存与耗时上升 | 改为 SQL `SUM(pay_amount)` |
| P2 | 前端无权限页面抛未捕获异常、页面空白 | 直接敲 URL 时体验差 | 路由加 `meta.perm` 守卫 + 各页面请求失败兜底 |
| P3 | 首页/登录页硬编码「22 部剧目」与实际不符 | 文案与数据不一致 | 首页改为按接口总数动态展示 |

---

## 十一、常见问题

**Q：启动报 `Access denied for user 'root'@'localhost'`**
A：`application.yml` 里的数据库密码不对，改成自己的。

**Q：页面能打开但数据都是空的**
A：后端没启动，或者 `theater_db.sql` 没导入。检查 <http://localhost:8080/api/plays> 是否有返回。

**Q：中文显示成乱码**
A：导入 SQL 时漏了 `--default-character-set=utf8mb4`。重新导入即可，表结构本身是 utf8mb4。

**Q：下单提示"座位已被他人选购"**
A：这是正常的并发保护。刷新页面重新选座即可。演示数据里约 20% 的座位已被预置为已售状态。

**Q：登录后一直跳回登录页**
A：token 过期（默认 2 小时）。重新登录即可。也可以改 `application.yml` 里的 `expire-seconds`。

---

## 十二、后续可扩展方向

- 接入真实支付（微信/支付宝沙箱）
- 用 Redis 实现分布式锁替代数据库条件更新，支撑更高并发
- 订单超时改用延迟队列（RabbitMQ / RocketMQ），精确到秒且不占数据库
- 选座页接入 WebSocket 实时推送座位状态
- 增加演出厅座位分区（VIP / 普通）与差异化定价
- 海报存储从本地磁盘换成对象存储（OSS / COS / MinIO），只需改 `UploadController` 的落盘实现，接口签名不变
- 退款走支付平台原路退回，并支持部分退款 / 退款失败重试（`theater_refund` 已按「一单多流水」的方向预留字段）
- 角色增删、订单 Excel 导出、后台操作日志
- 引入 Elasticsearch 做剧目全文检索

---

## License

MIT
