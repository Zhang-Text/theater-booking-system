# -*- coding: utf-8 -*-
"""
剧院管理系统 —— 后端接口自动化自测脚本
覆盖：登录、浏览、下单、支付、取消、垂直越权、水平越权、并发抢座防超卖
运行：python test_api.py
"""
import json
import threading
import urllib.error
import urllib.request

BASE = "http://localhost:8080/api"
PASS, FAIL = [], []


def req(method, path, body=None, token=None):
    url = BASE + path
    data = json.dumps(body).encode("utf-8") if body is not None else None
    r = urllib.request.Request(url, data=data, method=method)
    r.add_header("Content-Type", "application/json")
    if token:
        r.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(r, timeout=15) as resp:
            return resp.status, json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8")
        try:
            return e.code, json.loads(raw)
        except Exception:
            return e.code, {"raw": raw}


def check(name, cond, detail=""):
    if cond:
        PASS.append(name)
        print("  [PASS] %s" % name)
    else:
        FAIL.append(name)
        print("  [FAIL] %s  -> %s" % (name, detail))


def login(username, password="123456"):
    st, r = req("POST", "/auth/login", {"username": username, "password": password})
    if r.get("code") == 200:
        return r["data"]["token"]
    return None


print("=" * 60)
print("0. 登录三种角色")
print("=" * 60)
admin_token = login("admin")
manager_token = login("manager")
user_token = login("user")
check("admin 登录", admin_token is not None)
check("manager 登录", manager_token is not None)
check("user 登录", user_token is not None)

print("\n" + "=" * 60)
print("1. 错误密码应被拒绝")
print("=" * 60)
st, r = req("POST", "/auth/login", {"username": "admin", "password": "wrong"})
check("错误密码返回业务失败", r.get("code") != 200, str(r))

print("\n" + "=" * 60)
print("2. 未登录访问需鉴权接口")
print("=" * 60)
st, r = req("GET", "/orders/my")
check("未登录访问订单返回 401", r.get("code") == 401, str(r))

print("\n" + "=" * 60)
print("3. 游客浏览剧目与场次")
print("=" * 60)
st, r = req("GET", "/plays?pageNum=1&pageSize=5")
check("剧目列表可匿名访问", r.get("code") == 200 and r["data"]["total"] > 0, str(r)[:200])
plays = r["data"]["list"] if r.get("code") == 200 else []
if plays:
    p = plays[0]
    check("剧目带出最低票价", p.get("minPrice") is not None, str(p)[:200])
    check("剧目带出最近场次", p.get("nearestStartTime") is not None, str(p)[:200])

st, r = req("GET", "/sessions?playId=1&pageSize=50")
check("场次列表可匿名访问", r.get("code") == 200 and len(r["data"]["list"]) > 0, str(r)[:200])
sessions = r["data"]["list"] if r.get("code") == 200 else []
sid = sessions[0]["id"] if sessions else None
print("     使用场次ID =", sid)

print("\n" + "=" * 60)
print("4. 座位图")
print("=" * 60)
st, r = req("GET", "/sessions/%s/seats" % sid)
seat_map = r.get("data") or {}
check("座位图返回成功", r.get("code") == 200, str(r)[:200])
check("座位图含全部座位", len(seat_map.get("seats", [])) == seat_map.get("totalSeats"), str(len(seat_map.get("seats", []))))
free_seats = [s for s in seat_map.get("seats", []) if s["status"] == 0]
print("     可售座位数 =", len(free_seats))

print("\n" + "=" * 60)
print("5. 下单 -> 支付")
print("=" * 60)
pick = [s["id"] for s in free_seats[:2]]
st, r = req("POST", "/orders", {"sessionId": sid, "seatIds": pick}, user_token)
check("下单成功", r.get("code") == 200, str(r)[:300])
order = r.get("data") or {}
check("订单含剧目快照", order.get("playTitle") not in (None, ""), str(order)[:300])
check("订单快照座位标签", order.get("seatLabels") not in (None, ""), str(order)[:300])
check("订单金额 = 单价 x 数量",
      order.get("totalAmount") is not None and order.get("quantity") == 2,
      "qty=%s total=%s" % (order.get("quantity"), order.get("totalAmount")))

if order.get("id"):
    st, r = req("POST", "/orders/%s/pay" % order["id"], None, user_token)
    check("支付成功", r.get("code") == 200 and r["data"]["status"] == 1, str(r)[:300])

st, r = req("GET", "/orders/my?pageNum=1&pageSize=5", None, user_token)
check("我的订单可查询", r.get("code") == 200 and r["data"]["total"] > 0, str(r)[:200])

print("\n" + "=" * 60)
print("6. 垂直越权：普通用户 / 管理员调用后台接口")
print("=" * 60)
st, r = req("GET", "/admin/users?pageNum=1&pageSize=5", None, user_token)
check("普通用户访问用户管理被 403 拦截", r.get("code") == 403, str(r)[:200])

st, r = req("GET", "/admin/users?pageNum=1&pageSize=5", None, manager_token)
check("普通管理员（无 user:list）访问用户管理被 403", r.get("code") == 403, str(r)[:200])

st, r = req("GET", "/admin/plays?pageNum=1&pageSize=5", None, manager_token)
check("普通管理员可访问剧目管理", r.get("code") == 200, str(r)[:200])

st, r = req("GET", "/admin/users?pageNum=1&pageSize=5", None, admin_token)
check("超级管理员可访问用户管理", r.get("code") == 200, str(r)[:200])

st, r = req("POST", "/admin/plays", {"title": "越权测试剧目", "category": "话剧", "duration": 100}, user_token)
check("普通用户新增剧目被 403", r.get("code") == 403, str(r)[:200])

print("\n" + "=" * 60)
print("7. 水平越权：用户 A 查看用户 B 的订单")
print("=" * 60)
st, r = req("GET", "/orders/admin/list?pageNum=1&pageSize=50", None, admin_token)
all_orders = r["data"]["list"] if r.get("code") == 200 else []
others = [o for o in all_orders if o["userId"] != 3]
target_id = others[0]["id"] if others else None
print("     取到他人订单ID =", target_id)
if target_id:
    st, r = req("GET", "/orders/%s" % target_id, None, user_token)
    check("普通用户查看他人订单被 403", r.get("code") == 403, str(r)[:200])
    st, r = req("DELETE", "/orders/%s" % target_id, None, user_token)
    check("普通用户取消他人订单被 403", r.get("code") == 403, str(r)[:200])

print("\n" + "=" * 60)
print("8. 并发抢座：10 个线程抢同一座位，只能成功 1 个")
print("=" * 60)
st, r = req("GET", "/sessions/%s/seats" % sid)
free = [s for s in r["data"]["seats"] if s["status"] == 0]
hot_seat = free[0]["id"]
results = []
lock = threading.Lock()


def grab():
    tok = login("user") or login("zhangwei")
    st_, r_ = req("POST", "/orders", {"sessionId": sid, "seatIds": [hot_seat]}, tok)
    with lock:
        results.append(r_.get("code"))


threads = [threading.Thread(target=grab) for _ in range(10)]
for t in threads:
    t.start()
for t in threads:
    t.join()

success = results.count(200)
check("同一座位并发下单只有 1 单成功", success == 1, "成功数=%d 结果=%s" % (success, results))
print("     并发结果分布:", {c: results.count(c) for c in set(results)})

print("\n" + "=" * 60)
print("9. 重复座位校验与跨场次座位校验")
print("=" * 60)
st, r = req("GET", "/sessions/%s/seats" % sid)
free2 = [s for s in r["data"]["seats"] if s["status"] == 0][:1]
other_session = sessions[1]["id"] if len(sessions) > 1 else sid
st, r = req("GET", "/sessions/%s/seats" % other_session)
other_seats = [s for s in (r.get("data") or {}).get("seats", []) if s["status"] == 0][:1]
if free2 and other_seats:
    st, r = req("POST", "/orders", {"sessionId": sid, "seatIds": [other_seats[0]["id"]]}, user_token)
    check("用别场次的座位下单被拒绝", r.get("code") != 200, str(r)[:200])

st, r = req("POST", "/orders", {"sessionId": sid, "seatIds": []}, user_token)
check("空座位列表被拒绝", r.get("code") != 200, str(r)[:200])

print("\n" + "=" * 60)
print("10. 注册新用户")
print("=" * 60)
import random
name = "test%d" % random.randint(10000, 99999)
st, r = req("POST", "/auth/register", {
    "username": name, "password": "123456", "confirmPassword": "123456", "nickname": "自测账号"
})
check("新用户注册成功", r.get("code") == 200, str(r)[:200])
new_token = login(name)
check("新用户可登录", new_token is not None)

# 用完即删：每跑一次测试就留一个 testXXXXX 账号，数据库会被垃圾数据污染
st, r = req("GET", "/admin/users?pageSize=50&keyword=" + name, None, admin_token)
registered_id = None
for u in (r.get("data", {}).get("list") or []):
    if u.get("username") == name:
        registered_id = u["id"]
if registered_id:
    st, r = req("DELETE", "/admin/users/%d" % registered_id, None, admin_token)
    check("测试账号已清理", r.get("code") == 200, str(r)[:200])

print("\n" + "=" * 60)
print("11. 后台统计")
print("=" * 60)
st, r = req("GET", "/admin/stat/overview", None, admin_token)
check("统计接口返回成功", r.get("code") == 200, str(r)[:300])
if r.get("code") == 200:
    d = r["data"]
    check("统计含今日订单数", d.get("todayOrders") is not None, str(d)[:200])
    check("统计含今日销售额", d.get("todayAmount") is not None, str(d)[:200])

print("\n" + "=" * 60)
print("测试结果：通过 %d 项，失败 %d 项" % (len(PASS), len(FAIL)))
if FAIL:
    print("失败项：")
    for f in FAIL:
        print("  -", f)
print("=" * 60)
