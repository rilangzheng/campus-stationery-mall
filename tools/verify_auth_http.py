"""AI辅助：Cookie/CSRF真实HTTP验证，账户仅写独立测试库并在finally删除。

由 dev_backend.py verify-auth 调用。不保存密码、Cookie或token到验证证据。
"""
import http.cookiejar
import copy
import json
import secrets
import urllib.error
import urllib.request
import uuid


def verify_auth(base_url, checks, cleanup, include_cart=False, include_order=False, include_lifecycle=False):
    cookies = http.cookiejar.CookieJar()
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), urllib.request.HTTPCookieProcessor(cookies))
    username = "http_" + secrets.token_hex(5)
    password = secrets.token_urlsafe(18)
    account = {"username": username, "email": username + "@example.com", "password": password}

    def call(name, method, path, expected, body=None, token=None, validate=lambda data: True, client=opener):
        headers = {"Accept": "application/json"}
        if body is not None:
            headers["Content-Type"] = "application/json"
        if token:
            headers["X-CSRF-TOKEN"] = token
        request = urllib.request.Request(base_url + path, method=method, headers=headers,
                                         data=None if body is None else json.dumps(body).encode("utf-8"))
        try:
            response = client.open(request, timeout=10)
        except urllib.error.HTTPError as error:
            response = error
        raw = response.read()
        data = json.loads(raw) if raw else None
        passed = response.code == expected and validate(data)
        checks.append({"name": name, "method": method, "path": path, "expectedStatus": expected,
                       "actualStatus": response.code, "passed": passed})
        if not passed:
            raise RuntimeError("Auth HTTP validation failed: " + name)
        return data

    def session_cookie():
        return next(cookie for cookie in cookies if cookie.name == "JSESSIONID")

    try:
        call("anonymous current user", "GET", "/api/auth/me", 401)
        call("registration requires CSRF", "POST", "/api/auth/register", 403, account)
        token = call("guest CSRF", "GET", "/api/auth/csrf", 200, validate=lambda data: data["headerName"] == "X-CSRF-TOKEN")["token"]
        cookie = session_cookie()
        safe_cookie = cookie.has_nonstandard_attr("HttpOnly") and cookie.get_nonstandard_attr("SameSite", "").lower() == "lax"
        checks.append({"name": "local Session cookie HttpOnly and SameSite=Lax", "passed": safe_cookie})
        if not safe_cookie:
            raise RuntimeError("Unexpected Session cookie flags")
        call("register customer with string ID and no credentials", "POST", "/api/auth/register", 201, account, token,
             lambda data: data["role"] == "CUSTOMER" and isinstance(data["id"], str) and "passwordHash" not in data and "password" not in data)
        call("registration does not login", "GET", "/api/auth/me", 401)
        call("duplicate username", "POST", "/api/auth/register", 409, account, token,
             lambda data: data["code"] == "USERNAME_EXISTS")
        call("bad credentials", "POST", "/api/auth/login", 401, {"username":username, "password":"Incorrect123!"}, token,
             lambda data: data["code"] == "INVALID_CREDENTIALS")
        old_id = session_cookie().value
        logged = call("login", "POST", "/api/auth/login", 200, {"username":username, "password":password}, token)
        rotated = old_id != session_cookie().value
        checks.append({"name": "login rotates actual JSESSIONID", "passed": rotated})
        if not rotated:
            raise RuntimeError("Session ID was not rotated")
        call("Cookie restores identity", "GET", "/api/auth/me", 200, validate=lambda data: data["id"] == logged["id"])
        call("pre-login CSRF is rejected", "POST", "/api/auth/logout", 403, {}, token)
        token = call("refresh CSRF after login", "GET", "/api/auth/csrf", 200)["token"]
        call("customer denied admin route", "GET", "/api/admin/products", 403)
        if include_cart:
            call("empty own cart", "GET", "/api/cart/items", 200, validate=lambda data: data["items"] == [])
            item = call("add cart item", "POST", "/api/cart/items", 201, {"productId":"105","quantity":2}, token,
                        lambda data: data["lineTotal"] == "25.00" and data["available"])
            merged = call("merge same product", "POST", "/api/cart/items", 200, {"productId":"105","quantity":3}, token,
                          lambda data: data["id"] == item["id"] and data["quantity"] == 5 and data["lineTotal"] == "62.50")
            call("replace cart quantity", "PATCH", "/api/cart/items/" + merged["id"], 200, {"quantity":1}, token,
                 lambda data: data["quantity"] == 1 and data["lineTotal"] == "12.50")
            shortage = call("allow zero-stock product as unavailable", "POST", "/api/cart/items", 201, {"productId":"107","quantity":2}, token,
                            lambda data: not data["available"] and data["unavailableReason"] is not None)
            call("reject quantity above99", "POST", "/api/cart/items", 400, {"productId":"105","quantity":100}, token)
            call("delete unavailable item", "DELETE", "/api/cart/items/" + shortage["id"], 204, token=token)
            call("delete own item", "DELETE", "/api/cart/items/" + item["id"], 204, token=token)
            call("cart empty after delete", "GET", "/api/cart/items", 200, validate=lambda data: data["items"] == [])
        if include_order:
            call("prepare selected cart for order", "POST", "/api/cart/items", 201,
                 {"productId":"105","quantity":2}, token)
            request = {"requestKey":str(uuid.uuid4()),"items":[{"productId":"105","quantity":2}],
                       "receiver":{"name":"演示顾客","phone":"00000000000","address":"校园A栋"}}
            order = call("create pending order with database prices", "POST", "/api/orders", 201, request, token,
                         lambda data: data["status"] == "PENDING_PAYMENT" and data["totalAmount"] == "25.00"
                         and data["notificationEmail"] == account["email"] and data["items"][0]["unitPrice"] == "12.50"
                         and data["paymentMethod"] is None and data["allowedActions"] == ["MOCK_PAYMENT","CANCEL"])
            call("retry returns identical order", "POST", "/api/orders", 200, request, token, lambda data: data == order)
            call("read own persisted order", "GET", "/api/orders/" + order["id"], 200, validate=lambda data: data == order)
            call("selected cart cleared after order", "GET", "/api/cart/items", 200, validate=lambda data: data["items"] == [])
            changed = copy.deepcopy(request)
            changed["receiver"]["address"] = "校园B栋"
            call("changed request cannot reuse key", "POST", "/api/orders", 409, changed, token,
                 lambda data: data["code"] == "IDEMPOTENCY_CONFLICT")
            anonymous = urllib.request.build_opener(urllib.request.ProxyHandler({}))
            call("anonymous cannot read order", "GET", "/api/orders/" + order["id"], 401, client=anonymous)
            if include_lifecycle:
                path="/api/orders/" + order["id"]
                call("list own pending order without contact data", "GET", "/api/orders?status=PENDING_PAYMENT", 200,
                     validate=lambda data:data["total"]==1 and data["items"][0]["id"]==order["id"] and "receiver" not in data["items"][0])
                paid=call("mock payment records paidAt and MOCK", "POST", path+"/mock-payment", 200, {}, token,
                          lambda data:data["status"]=="PAID" and data["paymentMethod"]=="MOCK" and data["paidAt"] is not None and data["totalAmount"]=="25.00" and data["allowedActions"]==[])
                call("repeat payment returns same result", "POST", path+"/mock-payment", 200, {}, token, lambda data:data==paid)
                call("paid order cannot cancel", "POST", path+"/cancel", 409, {}, token, lambda data:data["code"]=="INVALID_ORDER_STATE")
                call("list paid filter", "GET", "/api/orders?status=PAID", 200,validate=lambda data:data["total"]==1)
                call("prepare second cart", "POST", "/api/cart/items", 201,{"productId":"105","quantity":2},token)
                another=copy.deepcopy(request);another["requestKey"]=str(uuid.uuid4())
                second=call("create second order for cancellation", "POST", "/api/orders", 201,another,token)
                second_path="/api/orders/"+second["id"]
                cancelled=call("cancel pending order", "POST", second_path+"/cancel",200,{},token,
                               lambda data:data["status"]=="CANCELLED" and data["cancelledAt"] is not None and data["paidAt"] is None and data["allowedActions"]==[])
                call("repeat cancellation returns same result", "POST",second_path+"/cancel",200,{},token,lambda data:data==cancelled)
                call("cancelled order cannot pay", "POST",second_path+"/mock-payment",409,{},token,lambda data:data["code"]=="INVALID_ORDER_STATE")
                call("list cancelled filter", "GET", "/api/orders?status=CANCELLED",200,validate=lambda data:data["total"]==1)
                call("list has both orders", "GET", "/api/orders",200,validate=lambda data:data["total"]==2)
                call("page beyond end preserves total", "GET", "/api/orders?page=3&size=1",200,validate=lambda data:data["total"]==2 and data["items"]==[])
                call("invalid order filter rejected", "GET", "/api/orders?status=BAD",400)
        replay_cookies = http.cookiejar.CookieJar()
        replay_cookies.set_cookie(copy.copy(session_cookie()))
        replay_client = urllib.request.build_opener(urllib.request.ProxyHandler({}), urllib.request.HTTPCookieProcessor(replay_cookies))
        call("logout", "POST", "/api/auth/logout", 204, {}, token)
        call("logout removes identity", "GET", "/api/auth/me", 401)
        call("replaying logged-out Session cookie is rejected", "GET", "/api/auth/me", 401, client=replay_client)
        call("logout CSRF is rejected", "POST", "/api/auth/login", 403, {"username":username,"password":password}, token)
        call("fresh CSRF after logout", "GET", "/api/auth/csrf", 200)
    finally:
        cleanup(username)
