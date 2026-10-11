"""云端业务验收：临时账号/商品，真实 HTTPS，finally 精确清理；不记录凭据。

仅用于本课程已授权服务器；通过本机 SSH 密钥及 sudo MySQL 设置测试管理员。
"""
import copy
import datetime
import http.cookiejar
import json
import os
from pathlib import Path
import re
import secrets
import subprocess
import urllib.error
import urllib.request
import urllib.parse
import uuid

ROOT = Path(__file__).resolve().parents[1]
BASE = None
SSH = None


def load_config(environment=None):
    """必须显式指定授权目标；配置错误在任何网络或数据库操作前终止。"""
    env = os.environ if environment is None else environment
    names = ('CAMPUS_VERIFY_BASE_URL', 'CAMPUS_VERIFY_SSH_TARGET', 'CAMPUS_VERIFY_SSH_KEY')
    if any(not env.get(name) for name in names):
        raise ValueError('请配置 CAMPUS_VERIFY_BASE_URL、CAMPUS_VERIFY_SSH_TARGET、CAMPUS_VERIFY_SSH_KEY')
    base, target, key = (env[name] for name in names)
    url = urllib.parse.urlsplit(base)
    if (url.scheme != 'https' or not url.hostname or url.username is not None
            or url.password is not None or url.path not in ('', '/') or url.query or url.fragment
            or any(char.isspace() for char in base)):
        raise ValueError('CAMPUS_VERIFY_BASE_URL 须为不含凭据、查询参数和路径的 HTTPS 站点地址')
    if not re.fullmatch(r'[a-zA-Z_][a-zA-Z0-9_-]*@[a-zA-Z0-9][a-zA-Z0-9.-]*', target):
        raise ValueError('CAMPUS_VERIFY_SSH_TARGET 须为 用户名@主机 格式')
    key_path = Path(key).expanduser().resolve()
    if not key_path.is_file():
        raise ValueError('CAMPUS_VERIFY_SSH_KEY 须指向本机已配置的密钥文件')
    return base.rstrip('/'), ['ssh', '-i', str(key_path), '-o', 'IdentitiesOnly=yes',
                             '-o', 'BatchMode=yes', '-o', 'StrictHostKeyChecking=yes', target, 'bash -s']


def remote(script):
    result = subprocess.run(SSH, input=script.encode(), capture_output=True, timeout=30)
    if result.returncode:
        raise RuntimeError("SSH/数据库操作失败；为避免泄露数据，不输出原始响应")
    return result.stdout.decode().strip()


def sql(statement):
    return remote("set -eu\nsudo -n mysql --default-character-set=utf8mb4 -N campus_stationery <<'SQL'\n"
                  + statement + "\nSQL\n")


class Client:
    def __init__(self, checks):
        self.cookies = http.cookiejar.CookieJar()
        self.opener = urllib.request.build_opener(urllib.request.ProxyHandler({}),
                                                  urllib.request.HTTPCookieProcessor(self.cookies))
        self.token = None
        self.checks = checks

    def call(self, name, method, path, status=200, body=None, valid=lambda data: True, csrf=True):
        headers = {"Accept": "application/json"}
        if body is not None:
            headers["Content-Type"] = "application/json"
        if csrf and self.token:
            headers["X-CSRF-TOKEN"] = self.token
        request = urllib.request.Request(BASE + path, method=method, headers=headers,
                  data=None if body is None else json.dumps(body).encode())
        try:
            response = self.opener.open(request, timeout=20)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            raw = response.read()
            data = json.loads(raw) if raw else None
            passed = response.code == status and valid(data)
            self.checks.append({"name": name, "method": method, "path": path,
                                "expectedStatus": status, "actualStatus": response.code, "passed": passed})
        if not passed:
            raise RuntimeError("业务验收失败：" + name)
        return data

    def csrf(self):
        self.token = self.call("获取当前 CSRF", "GET", "/api/auth/csrf")["token"]

    def register(self, username, password):
        self.csrf()
        return self.call("注册临时顾客", "POST", "/api/auth/register", 201,
                  {"username": username, "email": username + "@example.test", "password": password},
                  valid=lambda d: d["role"] == "CUSTOMER" and "passwordHash" not in d)

    def login(self, username, password):
        result = self.call("登录", "POST", "/api/auth/login", body={"username": username, "password": password})
        self.csrf()
        return result


def main():
    global BASE, SSH
    try:
        BASE, SSH = load_config()
    except (ValueError, OSError):
        print('配置错误：请核对 CAMPUS_VERIFY_BASE_URL、CAMPUS_VERIFY_SSH_TARGET、CAMPUS_VERIFY_SSH_KEY；未执行云端操作')
        return 2
    suffix = secrets.token_hex(4)
    names = ["cloud_" + suffix + role for role in ("a", "b", "m")]
    # 名称仅由本程序产生的 ASCII 字符构成，SQL 不接受外部输入。
    quoted = ",".join("'" + name + "'" for name in names)
    evidence = {"timestamp": datetime.datetime.now(datetime.timezone.utc).isoformat(),
                "baseUrl": BASE, "scope": "真实公网 HTTPS/API 与数据库验收；不等同于浏览器点击验收",
                "checks": [], "cleanupPassed": False, "passed": False}
    checks = evidence["checks"]
    category_id = product_id = None
    try:
        remote("set -eu\nsudo -n grep -qx 'SMTP_ENABLED=false' /etc/campus-stationery/backend.env\n")
        evidence["smtpEnabled"] = False
        evidence["baselineCounts"] = sql("SELECT COUNT(*) FROM app_user; SELECT COUNT(*) FROM product;").splitlines()
        clients = [Client(checks) for _ in names]
        passwords = [secrets.token_urlsafe(20) for _ in names]
        for client, name, password in zip(clients, names, passwords):
            client.register(name, password)
            client.call("注册后仍未登录", "GET", "/api/auth/me", 401)
        sql(f"UPDATE app_user SET role='ADMIN' WHERE username='{names[2]}' AND role='CUSTOMER';")
        customer, other, admin = clients
        for client, name, password in zip(clients, names, passwords):
            client.login(name, password)
            cookie = next(c for c in client.cookies if c.name == "JSESSIONID")
            passed = cookie.secure and cookie.has_nonstandard_attr("HttpOnly") and cookie.get_nonstandard_attr("SameSite", "").lower() == "lax"
            checks.append({"name": "HTTPS 会话 Secure/HttpOnly/SameSite=Lax", "passed": passed})
            if not passed:
                raise RuntimeError("Cookie 属性不符合预期")
        customer.call("顾客禁止管理接口", "GET", "/api/admin/products", 403)
        category = admin.call("创建临时分类", "POST", "/api/admin/categories", 201,
                              {"name": "云端验收_" + suffix, "sortOrder": 9999})
        category_id = int(category["id"])
        product = admin.call("创建临时商品", "POST", "/api/admin/products", 201,
                 {"categoryId": str(category_id), "name": "自动验收商品_" + suffix,
                  "specification": "验收后删除", "price": "12.50", "stock": 10, "status": "ON_SALE"})
        product_id = int(product["id"])
        pid = str(product_id)
        path = "/api/products/" + pid

        def stock(expected):
            customer.call("可售库存=" + str(expected), "GET", path, valid=lambda d: d["stock"] == expected)

        item = customer.call("加入购物车", "POST", "/api/cart/items", 201, {"productId": pid, "quantity": 1})
        item_path = "/api/cart/items/" + item["id"]
        other.call("不能读取他人购物车项进行修改", "PATCH", item_path, 404, {"quantity": 2})
        customer.call("合并购物车数量", "POST", "/api/cart/items", body={"productId": pid, "quantity": 1},
                      valid=lambda d: d["quantity"] == 2 and d["lineTotal"] == "25.00")
        customer.call("修改数量", "PATCH", item_path, body={"quantity": 3}, valid=lambda d: d["quantity"] == 3)
        customer.call("写操作禁止缺失 CSRF", "DELETE", item_path, 403, csrf=False)
        customer.call("删除购物车项", "DELETE", item_path, 204)
        customer.call("删除后购物车为空", "GET", "/api/cart/items", valid=lambda d: d["items"] == [])
        stock(10)

        def create_order():
            customer.call("准备下单商品", "POST", "/api/cart/items", 201, {"productId": pid, "quantity": 2})
            request = {"requestKey": str(uuid.uuid4()), "items": [{"productId": pid, "quantity": 2}],
                       "receiver": {"name": "自动验收", "phone": "00000000000", "address": "课程测试地址"}}
            order = customer.call("创建待付款订单", "POST", "/api/orders", 201, request,
                    valid=lambda d: d["status"] == "PENDING_PAYMENT" and d["totalAmount"] == "25.00")
            customer.call("重复请求返回同一订单", "POST", "/api/orders", body=request, valid=lambda d: d == order)
            customer.call("下单后购物车清空", "GET", "/api/cart/items", valid=lambda d: d["items"] == [])
            changed = copy.deepcopy(request)
            changed["receiver"]["address"] = "修改后的地址"
            customer.call("相同幂等键禁止变更内容", "POST", "/api/orders", 409, changed)
            return "/api/orders/" + order["id"], order["id"]

        order_path, oid = create_order()
        stock(8)
        other.call("禁止查看他人订单", "GET", order_path, 404)
        other.call("禁止支付他人订单", "POST", order_path + "/mock-payment", 404, {})
        cancelled = customer.call("取消待付款订单", "POST", order_path + "/cancel", body={}, valid=lambda d: d["status"] == "CANCELLED")
        customer.call("重复取消不重复恢复库存", "POST", order_path + "/cancel", body={}, valid=lambda d: d == cancelled)
        stock(10)
        customer.call("已取消订单禁止付款", "POST", order_path + "/mock-payment", 409, {})
        order_path, oid = create_order()
        stock(8)
        paid = customer.call("模拟支付", "POST", order_path + "/mock-payment", body={},
                  valid=lambda d: d["status"] == "PAID" and d["paymentMethod"] == "MOCK" and d["paidAt"] is not None)
        customer.call("重复支付保持同一结果", "POST", order_path + "/mock-payment", body={}, valid=lambda d: d == paid)
        stock(8)
        customer.call("已付款订单禁止取消", "POST", order_path + "/cancel", 409, {})
        customer.call("发货前禁止确认收货", "POST", order_path + "/confirm-receipt", 409, {})
        admin_path = "/api/admin/orders/" + oid
        shipped = admin.call("管理员发货并创建待发送通知", "POST", admin_path + "/ship", body={},
                     valid=lambda d: d["status"] == "SHIPPED" and d["notification"]["status"] == "PENDING")
        admin.call("重复发货保持同一通知任务", "POST", admin_path + "/ship", body={},
                   valid=lambda d: d["notification"]["id"] == shipped["notification"]["id"])
        other.call("禁止确认他人收货", "POST", order_path + "/confirm-receipt", 404, {})
        completed = customer.call("顾客确认收货", "POST", order_path + "/confirm-receipt", body={},
                      valid=lambda d: d["status"] == "COMPLETED" and d["completedAt"] is not None)
        customer.call("重复确认保持同一完成时间", "POST", order_path + "/confirm-receipt", body={}, valid=lambda d: d == completed)
        stock(8)
        db = sql(f"SELECT status, payment_method FROM orders WHERE id={int(oid)}; SELECT COUNT(*) FROM email_notification WHERE order_id={int(oid)};")
        checks.append({"name": "数据库确认 COMPLETED/MOCK 与单一通知任务", "passed": db.splitlines() == ["COMPLETED\tMOCK", "1"]})
        if not checks[-1]["passed"]:
            raise RuntimeError("数据库结果不符合预期")
        for client in clients:
            client.call("退出", "POST", "/api/auth/logout", 204, {})
            client.call("退出后身份失效", "GET", "/api/auth/me", 401)
        evidence["businessPassed"] = True
    except Exception as error:
        evidence["businessPassed"] = False
        evidence["failure"] = str(error) if isinstance(error, RuntimeError) else type(error).__name__
    finally:
        try:
            # 仅清理本次随机命名账号的关联记录，不重置原商品库存；外部引用会使事务失败。
            cleanup = f"""START TRANSACTION;
DELETE n FROM email_notification n JOIN orders o ON n.order_id=o.id JOIN app_user u ON o.user_id=u.id WHERE u.username IN ({quoted});
DELETE i FROM order_item i JOIN orders o ON i.order_id=o.id JOIN app_user u ON o.user_id=u.id WHERE u.username IN ({quoted});
DELETE o FROM orders o JOIN app_user u ON o.user_id=u.id WHERE u.username IN ({quoted});
DELETE c FROM cart_item c JOIN app_user u ON c.user_id=u.id WHERE u.username IN ({quoted});
DELETE FROM app_user WHERE username IN ({quoted});
"""
            if product_id:
                cleanup += f"DELETE FROM product WHERE id={product_id} AND name='自动验收商品_{suffix}';\n"
            if category_id:
                cleanup += f"DELETE FROM category WHERE id={category_id} AND name='云端验收_{suffix}';\n"
            cleanup += f"COMMIT; SELECT COUNT(*) FROM app_user WHERE username IN ({quoted});"
            if product_id:
                cleanup += f" SELECT COUNT(*) FROM product WHERE id={product_id};"
            if category_id:
                cleanup += f" SELECT COUNT(*) FROM category WHERE id={category_id};"
            rows = sql(cleanup).splitlines()
            evidence["cleanupPassed"] = all(row == "0" for row in rows) and bool(rows)
            evidence["afterCounts"] = sql("SELECT COUNT(*) FROM app_user; SELECT COUNT(*) FROM product;").splitlines()
        except Exception:
            evidence["cleanupFailure"] = "精确清理失败，需要人工检查本次测试记录"
        evidence["passed"] = evidence.get("businessPassed", False) and evidence["cleanupPassed"]
        target = ROOT / "docs/evidence/cloud-business.json"
        target.write_bytes((json.dumps(evidence, ensure_ascii=False, indent=2) + "\n").encode())
        print(json.dumps({"checks": len(checks), "passed": sum(c["passed"] for c in checks),
                          "cleanupPassed": evidence["cleanupPassed"], "overallPassed": evidence["passed"],
                          "failure": evidence.get("failure")}, ensure_ascii=False))
    return 0 if evidence["passed"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
