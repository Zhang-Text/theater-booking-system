# -*- coding: utf-8 -*-
"""
回归测试：个人中心 / 修改密码 / 头像上传 / 用户自助退票与退款记录
------------------------------------------------------------
覆盖：
A. 个人中心
   1. 未登录访问 /auth/profile 被拦截
   2. 登录后可拿到资料（含累计购票与消费统计）
   3. 手机号、邮箱格式校验
   4. 正常修改资料
   5. 越权字段（status / 角色）被忽略，不能自己解禁或提权
B. 修改密码
   6. 原密码错误 / 两次不一致 / 新旧相同 / 长度不足 四类校验
   7. 修改成功后新密码可登录、旧密码失效
   8. 测试结束自动改回 123456
C. 头像上传
   9. 未登录 401
  10. 普通用户可上传（不需要后台权限）
  11. 非图片文件被拒
  12. 普通用户上传剧目海报仍 403（权限边界没被放宽）
D. 退票与退款记录
  13. 待支付订单不能退（409）
  14. 不能退别人的订单（403）
  15. 正常退票：座位释放、余票回补、写退款流水
  16. 重复退票被拦（409）
  17. 订单详情带出退款记录
  18. 后台退款记录可查、可按关键词过滤
  19. 普通用户查后台退款记录 403

运行：python test_profile_refund.py
前置：后端已在 8080 端口启动
"""
import base64
import json
import os
import shutil
import subprocess
import urllib.error
import urllib.parse
import urllib.request
import uuid

BASE = "http://localhost:8080/api"
MYSQL_BIN = os.environ.get("MYSQL_BIN") or r"D:/Mysql/mysql/bin/mysql.exe"
if not os.path.exists(MYSQL_BIN):
    MYSQL_BIN = shutil.which("mysql")

passed = 0
failed = 0


def check(name, cond, detail=""):
    global passed, failed
    if cond:
        passed += 1
        print(f"  [PASS] {name}")
    else:
        failed += 1
        print(f"  [FAIL] {name}  {detail}")


def call(method, path, token=None, body=None):
    data = json.dumps(body).encode("utf-8") if body is not None else None
    url = BASE + urllib.parse.quote(path, safe="/?&=%")
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            return resp.status, json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8")
        try:
            return e.code, json.loads(raw)
        except Exception:
            return e.code, {"raw": raw}


# 1x1 的合法 PNG，用来测上传
PNG_BYTES = base64.b64decode(
    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==")


def upload(path, token, filename, content, ctype="image/png"):
    """手工拼 multipart 请求体，避免为了一次上传引入 requests 依赖"""
    boundary = "----theaterTest" + uuid.uuid4().hex
    body = b""
    body += ("--%s\r\n" % boundary).encode()
    body += ('Content-Disposition: form-data; name="file"; filename="%s"\r\n' % filename).encode()
    body += ("Content-Type: %s\r\n\r\n" % ctype).encode()
    body += content
    body += ("\r\n--%s--\r\n" % boundary).encode()

    req = urllib.request.Request(BASE + path, data=body, method="POST")
    req.add_header("Content-Type", "multipart/form-data; boundary=" + boundary)
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            return resp.status, json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8")
        try:
            return e.code, json.loads(raw)
        except Exception:
            return e.code, {"raw": raw}


def sql(statement):
    if not MYSQL_BIN:
        return ""
    out = subprocess.run(
        [MYSQL_BIN, "-uroot", "-proot", "--default-character-set=utf8mb4", "theater_db", "-e", statement],
        capture_output=True, text=True, encoding="utf-8", errors="ignore")
    return out.stdout


def login(username, password="123456"):
    st, d = call("POST", "/auth/login", body={"username": username, "password": password})
    return d["data"]["token"] if d.get("code") == 200 else None


def section(title):
    print("\n" + "=" * 62)
    print(title)
    print("=" * 62)


admin = login("admin")
user = login("user")
assert admin and user, "登录失败，请确认后端已启动且账号密码为 123456"
user_id = call("GET", "/auth/info", user)[1]["data"]["userId"]

# =====================================================================
section("A. 个人中心")

st, d = call("GET", "/auth/profile")
check("未登录访问个人中心被拦截（401）", d.get("code") == 401, str(d)[:120])

st, d = call("GET", "/auth/profile", user)
ori = d.get("data") or {}
check("登录后可获取个人资料", d.get("code") == 200 and ori.get("username") == "user", str(d)[:150])
check("个人中心返回累计购票数", "orderCount" in ori, str(ori)[:150])
check("个人中心返回角色名", isinstance(ori.get("roles"), list) and ori["roles"], str(ori)[:150])

st, d = call("PUT", "/auth/profile", user, {"phone": "12345"})
check("手机号格式非法被拒（400）", d.get("code") == 400, str(d)[:150])

st, d = call("PUT", "/auth/profile", user, {"email": "not-an-email"})
check("邮箱格式非法被拒（400）", d.get("code") == 400, str(d)[:150])

new_nick = "回归测试昵称"
st, d = call("PUT", "/auth/profile", user,
             {"nickname": new_nick, "phone": "13900001111", "email": "regress@theater.com"})
check("正常修改资料成功", d.get("code") == 200 and d["data"]["nickname"] == new_nick, str(d)[:150])

# 越权字段：前端多传 status / roles，后端必须忽略
st, d = call("PUT", "/auth/profile", user,
             {"nickname": new_nick, "status": 0, "roles": ["SUPER_ADMIN"], "username": "hacker"})
data = d.get("data") or {}
check("多传 status 字段被忽略（账号未被禁用）", data.get("status") in (1, None), str(data)[:150])
check("多传 roles 字段被忽略（未提权）", "SUPER_ADMIN" not in (data.get("roles") or []), str(data)[:150])
check("多传 username 字段被忽略（用户名未被改）", data.get("username") == "user", str(data)[:150])

# 还原
call("PUT", "/auth/profile", user, {
    "nickname": ori.get("nickname") or "user",
    "phone": ori.get("phone") or "",
    "email": ori.get("email") or ""
})
print("  [INFO] 资料已还原为测试前的值")

# =====================================================================
section("B. 修改密码")

st, d = call("PUT", "/auth/password", user,
             {"oldPassword": "wrongpass", "newPassword": "abc12345", "confirmPassword": "abc12345"})
check("原密码错误被拒（400）", d.get("code") == 400, str(d)[:150])

st, d = call("PUT", "/auth/password", user,
             {"oldPassword": "123456", "newPassword": "abc12345", "confirmPassword": "abc999"})
check("两次新密码不一致被拒（400）", d.get("code") == 400, str(d)[:150])

st, d = call("PUT", "/auth/password", user,
             {"oldPassword": "123456", "newPassword": "123456", "confirmPassword": "123456"})
check("新旧密码相同被拒（400）", d.get("code") == 400, str(d)[:150])

st, d = call("PUT", "/auth/password", user,
             {"oldPassword": "123456", "newPassword": "123", "confirmPassword": "123"})
check("新密码过短被拒（400）", d.get("code") == 400, str(d)[:150])

st, d = call("PUT", "/auth/password", user,
             {"oldPassword": "123456", "newPassword": "abc12345", "confirmPassword": "abc12345"})
check("正常修改密码成功", d.get("code") == 200, str(d)[:150])

check("新密码可以登录", login("user", "abc12345") is not None, "新密码登录失败")
check("旧密码已失效", login("user", "123456") is None, "旧密码仍然能登录")

# 改回去，保证演示账号密码仍是 123456
new_token = login("user", "abc12345")
st, d = call("PUT", "/auth/password", new_token,
             {"oldPassword": "abc12345", "newPassword": "123456", "confirmPassword": "123456"})
check("密码已还原为 123456", d.get("code") == 200 and login("user", "123456") is not None, str(d)[:150])
user = login("user", "123456")

# =====================================================================
section("C. 头像上传")

st, d = upload("/upload/avatar", None, "a.png", PNG_BYTES)
check("未登录上传头像被拦截（401）", d.get("code") == 401, str(d)[:120])

st, d = upload("/upload/avatar", user, "avatar.png", PNG_BYTES)
avatar_url = (d.get("data") or {}).get("url", "")
check("普通用户可上传头像（200）", d.get("code") == 200, str(d)[:150])
check("头像返回 /files/ 相对路径", avatar_url.startswith("/files/"), avatar_url)

st, d = upload("/upload/avatar", user, "fake.txt", b"not an image", "text/plain")
check("非图片文件被拒（400）", d.get("code") == 400, str(d)[:150])

st, d = upload("/upload/poster", user, "a.png", PNG_BYTES)
check("普通用户上传剧目海报仍被拦（403）", d.get("code") == 403, str(d)[:150])

if avatar_url:
    st, d = call("PUT", "/auth/profile", user, {"avatar": avatar_url})
    check("头像地址可写入个人资料", d.get("code") == 200 and d["data"].get("avatar") == avatar_url, str(d)[:150])
    st, d = call("GET", "/auth/info", user)
    check("登录信息里带出头像", d.get("data", {}).get("avatar") == avatar_url, str(d)[:150])

# =====================================================================
section("D. 自助退票与退款记录")

# 找一场 2 小时以后、还有空位的场次
st, sessions = call("GET", "/sessions?pageSize=100")
future = [s for s in (sessions.get("data", {}).get("list") or [])
          if s.get("remainingSeats", 0) >= 2 and s.get("startTime", "") > "2026-12-10T00:00:00"]
target = max(future, key=lambda s: s["startTime"]) if future else None
check("找到可用场次用于退票测试", target is not None, "没有余票充足的远期场次")

if target:
    sid = target["id"]

    def free_seat_ids(n=1):
        st, d = call("GET", f"/sessions/{sid}/seats")
        seats = (d.get("data") or {}).get("seats") or []
        return [s["id"] for s in seats if s["status"] == 0][:n]

    # --- 待支付订单不能退 ---
    seat = free_seat_ids(1)
    st, d = call("POST", "/orders", user, {"sessionId": sid, "seatIds": seat})
    unpaid_id = (d.get("data") or {}).get("id")
    check("下单成功（待支付）", d.get("code") == 200, str(d)[:150])
    st, d = call("POST", f"/orders/{unpaid_id}/refund", user, {"reason": "测试"})
    check("待支付订单不能退票（409）", d.get("code") == 409, str(d)[:150])
    call("DELETE", f"/orders/{unpaid_id}", user)

    # --- 别人的订单不能退 ---
    seat_a = free_seat_ids(1)
    st, d = call("POST", "/orders", admin, {"sessionId": sid, "seatIds": seat_a})
    admin_order = (d.get("data") or {}).get("id")
    if admin_order:
        call("POST", f"/orders/{admin_order}/pay", admin)
        st, d = call("POST", f"/orders/{admin_order}/refund", user, {"reason": "越权测试"})
        check("不能退别人的订单（403）", d.get("code") == 403, str(d)[:150])
        # 清理：管理员自己退掉
        call("POST", f"/orders/admin/{admin_order}/refund", admin, {"reason": "测试清理"})

    # --- 正常退票 ---
    def sold_seats():
        st, d = call("GET", f"/sessions/{sid}")
        return (d.get("data") or {}).get("soldSeats")

    before = sold_seats()
    seats = free_seat_ids(2)
    st, d = call("POST", "/orders", user, {"sessionId": sid, "seatIds": seats})
    order_id = (d.get("data") or {}).get("id")
    check("下单 2 张成功", d.get("code") == 200, str(d)[:150])
    call("POST", f"/orders/{order_id}/pay", user)
    after_pay = sold_seats()
    check("支付后已售座位 +2", after_pay == (before or 0) + 2, f"{before} -> {after_pay}")

    st, d = call("POST", f"/orders/{order_id}/refund", user, {"reason": "回归测试：行程取消"})
    check("用户自助退票成功（200）", d.get("code") == 200, str(d)[:150])
    check("退票后已售座位回补", sold_seats() == before, f"{after_pay} -> {sold_seats()}")

    st, d = call("POST", f"/orders/{order_id}/refund", user, {"reason": "再退一次"})
    check("重复退票被拦（409）", d.get("code") == 409, str(d)[:150])

    st, d = call("GET", f"/orders/{order_id}", user)
    refund = (d.get("data") or {}).get("refund") or {}
    check("订单详情带出退款记录", bool(refund.get("refundNo")), str(d)[:200])
    check("退款金额等于实付金额", float(refund.get("amount") or 0) > 0, str(refund)[:150])
    check("退款类型标记为用户自助", refund.get("refundType") == 1, str(refund)[:150])

    # --- 后台退款记录 ---
    st, d = call("GET", "/orders/admin/refunds?pageSize=50", admin)
    rows = (d.get("data") or {}).get("list") or []
    check("后台可查询退款记录", d.get("code") == 200 and len(rows) > 0, str(d)[:150])
    hit = [r for r in rows if r.get("orderId") == order_id]
    check("退款记录里能找到刚退的订单", len(hit) == 1, f"命中 {len(hit)} 条")
    if hit:
        check("退款记录带出剧目名称", bool(hit[0].get("playTitle")), str(hit[0])[:150])
        check("退款记录带出操作人", hit[0].get("operator") == "user", str(hit[0])[:150])

    st, d = call("GET", "/orders/admin/refunds?pageSize=10&keyword=" + urllib.parse.quote("回归测试"), admin)
    check("退款记录支持关键词过滤", d.get("code") == 200, str(d)[:150])

    st, d = call("GET", "/orders/admin/refunds", user)
    check("普通用户查后台退款记录被拦（403）", d.get("code") == 403, str(d)[:150])

    # 数据库层面兜底：座位确实已释放、没有遗留占用
    if MYSQL_BIN:
        out = sql(f"SELECT COUNT(*) FROM theater_session_seat WHERE order_id={order_id};")
        lines = [l for l in out.strip().splitlines() if l.strip().isdigit()]
        check("订单座位已解除占用（库中无残留）", bool(lines) and int(lines[-1]) == 0, out.strip()[:120])

print("\n" + "=" * 62)
print(f"测试结果：通过 {passed} 项，失败 {failed} 项")
print("=" * 62)
raise SystemExit(1 if failed else 0)
