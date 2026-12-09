# -*- coding: utf-8 -*-
"""
回归测试：验证已修复的缺陷
------------------------------------------------------------
覆盖：
1. 游客可访问场次详情（此前 401）
2. 普通管理员可查看订单详情（此前 403）
3. 退票真正释放座位并回补余票（此前只改订单状态）
4. 超时支付时订单被真正取消、座位立即释放（此前事务回滚导致取消未落库）
5. 并发抢座失败返回 409 冲突码（此前混用 500）
6. 换演出厅后座位图重建、总座位数同步（此前不动座位，产生脏数据）
7. 剧目存在已停售场次时不允许删除（此前可删，留下孤儿场次）

需要本机 MySQL 客户端做数据构造，找不到时自动跳过相关用例。
运行：python test_fixes.py
"""
import json
import os
import shutil
import subprocess
import threading
import urllib.error
import urllib.parse
import urllib.request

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
    # 查询参数里有中文时必须编码，否则 urllib 会用 ascii 直接拼 URL 报错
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
manager = login("manager")
user = login("user")

# ---------------------------------------------------------------------
section("1. 游客访问场次详情")
st, d = call("GET", "/sessions/1")
check("游客可访问 /sessions/{id}（不再 401）", d.get("code") == 200, str(d)[:150])
check("场次详情带剧目名", d.get("data", {}).get("playTitle") not in (None, ""), str(d)[:150])

# ---------------------------------------------------------------------
section("2. 普通管理员查看订单详情")
st, lst = call("GET", "/orders/admin/list?pageSize=1", manager)
oid = lst["data"]["list"][0]["id"] if lst.get("code") == 200 and lst["data"]["list"] else None
check("普通管理员能拿到订单列表", oid is not None, str(lst)[:150])
if oid:
    st, d = call("GET", f"/orders/{oid}", manager)
    check("普通管理员可查看任意订单详情（不再 403）", d.get("code") == 200, str(d)[:150])

# 越权基线不能破：普通用户仍然看不到「别人」的订单
my_id = call("GET", "/auth/info", user)[1]["data"]["userId"]
st, all_orders = call("GET", "/orders/admin/list?pageSize=50", manager)
others = [o for o in (all_orders.get("data", {}).get("list") or []) if o["userId"] != my_id]
if others:
    st, other = call("GET", f"/orders/{others[0]['id']}", user)
    check("普通用户查看他人订单仍被拦截", other.get("code") == 403, str(other)[:150])
else:
    print("  [SKIP] 没有其他用户的订单可供越权测试")

# ---------------------------------------------------------------------
section("3. 退票是否真正释放座位")
st, sessions = call("GET", "/sessions?pageSize=20")
target = None
for s in sessions["data"]["list"]:
    if s["remainingSeats"] >= 2:
        target = s
        break
seat_map = call("GET", f"/sessions/{target['id']}/seats")[1]["data"]
free_ids = [x["id"] for x in seat_map["seats"] if x["status"] == 0][:2]
sold_before = seat_map["soldSeats"]

st, d = call("POST", "/orders", user, {"sessionId": target["id"], "seatIds": free_ids})
order = d.get("data")
check("下单成功", d.get("code") == 200, str(d)[:200])
if order:
    st, d = call("POST", f"/orders/{order['id']}/pay", user)
    check("支付成功", d.get("code") == 200, str(d)[:200])

    st, d = call("POST", f"/orders/admin/{order['id']}/refund", admin)
    check("退票接口返回成功", d.get("code") == 200, str(d)[:200])

    after = call("GET", f"/sessions/{target['id']}/seats")[1]["data"]
    released = [x for x in after["seats"] if x["id"] in free_ids]
    check("退票后座位回到可售（此前停留在已售）",
          all(x["status"] == 0 for x in released), str(released))
    check(f"退票后余票回补（{sold_before} -> {after['soldSeats']}）",
          after["soldSeats"] == sold_before, f"before={sold_before} after={after['soldSeats']}")

# ---------------------------------------------------------------------
section("4. 超时支付：订单要真的被取消")
if MYSQL_BIN:
    seat_map = call("GET", f"/sessions/{target['id']}/seats")[1]["data"]
    free = [x for x in seat_map["seats"] if x["status"] == 0][:1]
    st, d = call("POST", "/orders", user, {"sessionId": target["id"], "seatIds": [free[0]["id"]]})
    exp_order = d.get("data")
    check("构造待支付订单", exp_order is not None, str(d)[:200])
    if exp_order:
        sql(f"UPDATE theater_order SET expire_time = DATE_SUB(NOW(), INTERVAL 1 MINUTE) "
            f"WHERE id = {exp_order['id']};")
        st, d = call("POST", f"/orders/{exp_order['id']}/pay", user)
        check("超时支付返回冲突码 409（而非 500）", d.get("code") == 409, str(d)[:200])

        row = sql(f"SELECT status FROM theater_order WHERE id={exp_order['id']};")
        check("订单状态已真正变为已取消（此前被事务回滚）",
              "2" in row.replace("status", "").strip(), row.strip())
        seat_row = sql(f"SELECT status FROM theater_session_seat WHERE id={free[0]['id']};")
        check("座位已立即释放（不用等定时任务）",
              seat_row.strip().split()[-1] == "0", seat_row.strip())
else:
    print("  [SKIP] 本机没有 mysql 客户端，跳过超时支付用例")

# ---------------------------------------------------------------------
section("5. 并发抢座：失败方返回冲突码")
seat_map = call("GET", f"/sessions/{target['id']}/seats")[1]["data"]
free = [x for x in seat_map["seats"] if x["status"] == 0][:1]
results = []


def grab():
    tk = login("user")
    st, d = call("POST", "/orders", tk, {"sessionId": target["id"], "seatIds": [free[0]["id"]]})
    results.append(d.get("code"))


threads = [threading.Thread(target=grab) for _ in range(5)]
[t.start() for t in threads]
[t.join() for t in threads]
check("同一座位只有 1 单成功", results.count(200) == 1, str(results))
check("失败方全部返回 409（不再混用 500）",
      all(c == 409 for c in results if c != 200) and len(results) == 5, str(results))

# ---------------------------------------------------------------------
section("6. 换演出厅后座位图重建")
st, d = call("POST", "/admin/plays", admin,
             {"title": "_回归测试剧目", "category": "话剧", "duration": 100, "status": 1})
check("新增测试剧目", d.get("code") == 200, str(d)[:150])
st, pl = call("GET", "/admin/plays?keyword=_回归测试剧目", admin)
pid = pl["data"]["list"][0]["id"] if pl.get("data") and pl["data"]["list"] else None
if pid:
    st, d = call("POST", "/admin/sessions", admin,
                 {"playId": pid, "hallId": 3, "startTime": "2027-08-01T19:30:00",
                  "price": 180, "status": 1})
    check("新增场次（3号厅 8x12=96 座）", d.get("code") == 200, str(d)[:150])
    st, sl = call("GET", f"/admin/sessions?playId={pid}", admin)
    sid = sl["data"]["list"][0]["id"] if sl.get("data") and sl["data"]["list"] else None
    check("场次总座位数 = 96", sl["data"]["list"][0]["totalSeats"] == 96, str(sl["data"]["list"][:1]))

    st, d = call("PUT", f"/admin/sessions/{sid}", admin,
                 {"playId": pid, "hallId": 1, "startTime": "2027-08-01T19:30:00",
                  "price": 180, "status": 1})
    check("换成 1 号厅（12x16=192 座）", d.get("code") == 200, str(d)[:150])
    after = call("GET", f"/sessions/{sid}/seats")[1]["data"]
    check("换厅后总座位数同步为 192（此前仍是 96）", after["totalSeats"] == 192,
          f"totalSeats={after['totalSeats']}")
    check("换厅后座位图重建为 192 个（此前仍是旧座位）", len(after["seats"]) == 192,
          f"seats={len(after['seats'])}")

    # 7. 只停售不删除场次时，剧目不允许删除
    call("PUT", f"/admin/sessions/{sid}", admin,
         {"playId": pid, "hallId": 1, "startTime": "2027-08-01T19:30:00",
          "price": 180, "status": 0})
    st, d = call("DELETE", f"/admin/plays/{pid}", admin)
    check("场次仅停售时，删除剧目被拒绝（此前可删，留下孤儿场次）",
          d.get("code") == 409, str(d)[:200])

    st, d = call("DELETE", f"/admin/sessions/{sid}", admin)
    check("删除场次", d.get("code") == 200, str(d)[:150])
    st, d = call("DELETE", f"/admin/plays/{pid}", admin)
    check("场次清空后剧目可删除", d.get("code") == 200, str(d)[:150])

# ---------------------------------------------------------------------
print("\n" + "=" * 62)
print(f"回归测试结果：通过 {passed} 项，失败 {failed} 项")
print("=" * 62)
if failed:
    raise SystemExit(1)
