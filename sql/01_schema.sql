-- =====================================================================
--  剧院票务管理系统  ——  数据库建表脚本
--  MySQL 8.0+ / utf8mb4
--
--  设计说明（面试可直接讲）：
--  1) 权限模型采用标准 RBAC：用户 - 角色 - 权限，两张关联表，共 5 张表。
--     用户与角色、角色与权限都是多对多，所以中间表用联合主键。
--  2) 订单表做「反范式快照」：下单瞬间把剧目名、场次时间、座位、单价
--     冗余写进订单。剧目后续改名改价，历史订单不会跟着变。
--  3) 防超卖靠「场次座位表」的条件更新 + 唯一索引，而不是先查后改。
--     唯一索引 (session_id, seat_row, seat_col) 保证一个场次一个座位只有一行，
--     条件更新 UPDATE ... WHERE status = 0 保证同一座位只会被一个人抢到。
-- =====================================================================

DROP DATABASE IF EXISTS theater_db;
CREATE DATABASE theater_db DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE theater_db;

-- ---------------------------------------------------------------------
-- 一、RBAC 权限模型（5 张表）
-- ---------------------------------------------------------------------

-- 1. 用户表
CREATE TABLE sys_user
(
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    username    VARCHAR(50)  NOT NULL COMMENT '登录账号',
    password    VARCHAR(100) NOT NULL COMMENT '密码（BCrypt 加密，不可逆）',
    nickname    VARCHAR(50)  DEFAULT NULL COMMENT '昵称',
    phone       VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
    email       VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
    avatar      VARCHAR(255) DEFAULT NULL COMMENT '头像地址',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1正常 0禁用',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删 1已删',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    KEY idx_phone (phone)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='用户表';

-- 2. 角色表
CREATE TABLE sys_role
(
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '角色ID',
    role_code   VARCHAR(50) NOT NULL COMMENT '角色编码：SUPER_ADMIN / ADMIN / USER',
    role_name   VARCHAR(50) NOT NULL COMMENT '角色名称',
    description VARCHAR(200) DEFAULT NULL COMMENT '描述',
    status      TINYINT     NOT NULL DEFAULT 1 COMMENT '状态：1启用 0禁用',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='角色表';

-- 3. 权限表（菜单 + 按钮统一用权限码描述，如 play:add）
CREATE TABLE sys_permission
(
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '权限ID',
    parent_id   BIGINT       NOT NULL DEFAULT 0 COMMENT '父权限ID，0 表示顶级',
    perm_code   VARCHAR(100) NOT NULL COMMENT '权限码，如 play:add',
    perm_name   VARCHAR(50)  NOT NULL COMMENT '权限名称',
    perm_type   TINYINT      NOT NULL DEFAULT 2 COMMENT '类型：1菜单 2按钮/接口',
    path        VARCHAR(100) DEFAULT NULL COMMENT '前端路由或说明',
    sort        INT          NOT NULL DEFAULT 0 COMMENT '排序',
    PRIMARY KEY (id),
    UNIQUE KEY uk_perm_code (perm_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='权限表';

-- 4. 用户-角色关联表（多对多）
CREATE TABLE sys_user_role
(
    user_id BIGINT NOT NULL COMMENT '用户ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    PRIMARY KEY (user_id, role_id),
    KEY idx_role_id (role_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='用户角色关联表';

-- 5. 角色-权限关联表（多对多）
CREATE TABLE sys_role_permission
(
    role_id       BIGINT NOT NULL COMMENT '角色ID',
    permission_id BIGINT NOT NULL COMMENT '权限ID',
    PRIMARY KEY (role_id, permission_id),
    KEY idx_permission_id (permission_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='角色权限关联表';

-- ---------------------------------------------------------------------
-- 二、剧院业务表
-- ---------------------------------------------------------------------

-- 6. 演出厅
CREATE TABLE theater_hall
(
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '演出厅ID',
    hall_name   VARCHAR(50) NOT NULL COMMENT '厅名，如 1号厅',
    row_count   INT         NOT NULL DEFAULT 10 COMMENT '座位行数',
    col_count   INT         NOT NULL DEFAULT 12 COMMENT '座位列数',
    description VARCHAR(200) DEFAULT NULL COMMENT '描述',
    status      TINYINT     NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用',
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='演出厅表';

-- 7. 剧目
CREATE TABLE theater_play
(
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '剧目ID',
    title       VARCHAR(100)  NOT NULL COMMENT '剧目名称',
    category    VARCHAR(30)   NOT NULL COMMENT '分类：话剧/音乐剧/儿童剧/戏曲/舞剧',
    director    VARCHAR(50)   DEFAULT NULL COMMENT '导演',
    actors      VARCHAR(300)  DEFAULT NULL COMMENT '主演',
    duration    INT           NOT NULL DEFAULT 120 COMMENT '时长（分钟）',
    poster      VARCHAR(255)  DEFAULT NULL COMMENT '海报地址',
    description TEXT COMMENT '剧情简介',
    status      TINYINT       NOT NULL DEFAULT 1 COMMENT '状态：1上架 0下架',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted     TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_status (status),
    KEY idx_category (category)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='剧目表';

-- 8. 场次（一个剧目在一个厅的一个时间段演一场）
CREATE TABLE theater_session
(
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '场次ID',
    play_id     BIGINT        NOT NULL COMMENT '剧目ID',
    hall_id     BIGINT        NOT NULL COMMENT '演出厅ID',
    start_time  DATETIME      NOT NULL COMMENT '开演时间',
    end_time    DATETIME      NOT NULL COMMENT '散场时间',
    price       DECIMAL(10, 2) NOT NULL COMMENT '票价（按场次定价，不同场次可不同价）',
    total_seats INT           NOT NULL DEFAULT 0 COMMENT '总座位数',
    sold_seats  INT           NOT NULL DEFAULT 0 COMMENT '已售座位数（含锁定）',
    status      TINYINT       NOT NULL DEFAULT 1 COMMENT '状态：1售票中 0已结束/停售',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_play_id (play_id),
    KEY idx_start_time (start_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='演出场次表';

-- 9. 场次座位表 —— 防超卖的核心表
--    一个场次开售时，按演出厅的行列数批量生成座位行。
--    status 0可售 / 1锁定 / 2已售，抢座时用条件更新把 0 改成 1，
--    影响行数为 0 就说明被别人抢走了。
CREATE TABLE theater_session_seat
(
    id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    session_id      BIGINT      NOT NULL COMMENT '场次ID',
    seat_row        INT         NOT NULL COMMENT '排号，从1开始',
    seat_col        INT         NOT NULL COMMENT '座号，从1开始',
    seat_label      VARCHAR(30) NOT NULL COMMENT '座位显示名，如 3排5座',
    status          TINYINT     NOT NULL DEFAULT 0 COMMENT '状态：0可售 1锁定 2已售',
    order_id        BIGINT      DEFAULT NULL COMMENT '关联订单ID',
    lock_expire_time DATETIME   DEFAULT NULL COMMENT '锁座过期时间，超时自动释放',
    PRIMARY KEY (id),
    UNIQUE KEY uk_session_seat (session_id, seat_row, seat_col) COMMENT '同一场次同一座位唯一，兜底防重复',
    KEY idx_session_status (session_id, status),
    KEY idx_order_id (order_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='场次座位表（库存与防超卖核心）';

-- 10. 订单表（含反范式快照）
CREATE TABLE theater_order
(
    id           BIGINT         NOT NULL AUTO_INCREMENT COMMENT '订单ID',
    order_no     VARCHAR(32)    NOT NULL COMMENT '业务订单号',
    user_id      BIGINT         NOT NULL COMMENT '下单用户ID',
    session_id   BIGINT         NOT NULL COMMENT '场次ID',

    -- ↓↓↓ 以下为下单瞬间的快照字段，只写不更新 ↓↓↓
    play_title   VARCHAR(100)   NOT NULL COMMENT '快照：剧目名称',
    hall_name    VARCHAR(50)    NOT NULL COMMENT '快照：演出厅名称',
    session_time DATETIME       NOT NULL COMMENT '快照：开演时间',
    seat_labels  VARCHAR(500)   NOT NULL COMMENT '快照：座位，如 3排5座,3排6座',
    unit_price   DECIMAL(10, 2) NOT NULL COMMENT '快照：下单时单价',
    quantity     INT            NOT NULL COMMENT '购票张数',
    -- ↑↑↑ 快照字段结束 ↑↑↑

    total_amount DECIMAL(10, 2) NOT NULL COMMENT '订单总额',
    pay_amount   DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '实付金额',
    status       TINYINT        NOT NULL DEFAULT 0 COMMENT '状态：0待支付 1已支付 2已取消 3已完成',
    create_time  DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下单时间',
    expire_time  DATETIME       NOT NULL COMMENT '支付截止时间（超时自动取消）',
    pay_time     DATETIME       DEFAULT NULL COMMENT '支付时间',
    cancel_time  DATETIME       DEFAULT NULL COMMENT '取消时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_user_id (user_id),
    KEY idx_session_id (session_id),
    KEY idx_status_expire (status, expire_time) COMMENT '定时任务扫超时订单用'
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='订单表';
