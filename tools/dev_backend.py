"""Local backend commands. Uses a dedicated MySQL instance under .local/mysql-dev.

Credentials are generated locally; this script never connects to existing services.
prepare: start/init private databases. test: run Maven tests/package.
verify: test/package and HTTP startup checks, then stop private MySQL.
verify-auth: also verify account/Cookie/CSRF HTTP using the independent test database.
verify-cart: also verify authenticated cart HTTP using the independent test database.
verify-order: also verify order creation, retry and detail; restore only test-account stock.
verify-lifecycle: also verify order list, mock payment and cancellation.
run: run packaged backend in foreground. stop-db: stop only the private MySQL.
"""
import argparse
import json
import os
from pathlib import Path
import secrets
import shutil
import socket
import subprocess
import time
import urllib.error
import urllib.request
import urllib.parse

ROOT = Path(__file__).resolve().parents[1]
LOCAL = ROOT / ".local/mysql-dev"
CREDENTIALS = LOCAL / "credentials.json"
BACKEND = ROOT / "backend"
FLAGS = subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0


def free_port():
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=["prepare", "test", "verify", "verify-auth", "verify-cart", "verify-order", "verify-lifecycle", "run", "stop-db"])
    args = parser.parse_args()
    mysql = shutil.which("mysql")
    if not mysql:
        raise SystemExit("mysql not found on PATH")
    mysqld = Path(mysql).with_name("mysqld.exe" if os.name == "nt" else "mysqld")
    LOCAL.mkdir(parents=True, exist_ok=True)
    if not CREDENTIALS.exists():
        if args.command == "stop-db":
            print("Private database has not been initialized.")
            return
        cfg = {"port": free_port(), "rootPassword": secrets.token_hex(24),
               "appPassword": secrets.token_hex(24), "initialized": False}
        CREDENTIALS.write_text(json.dumps(cfg), encoding="utf-8")
    cfg = json.loads(CREDENTIALS.read_text(encoding="utf-8"))
    data = LOCAL / "data"

    def sql(statement, *, initial=False, timeout=15):
        env = os.environ.copy()
        if initial:
            env.pop("MYSQL_PWD", None)
        else:
            env["MYSQL_PWD"] = cfg["rootPassword"]
        return subprocess.run([mysql, "--no-defaults", "--protocol=TCP", "-h", "127.0.0.1",
                               f"--port={cfg['port']}", "-u", "root", "--connect-timeout=2",
                               "--default-character-set=utf8mb4", "--batch", "--skip-column-names"],
                              input=statement.encode("utf-8"), capture_output=True, env=env,
                              timeout=timeout, creationflags=FLAGS)

    def checked_sql(statement, **kwargs):
        result = sql(statement, **kwargs)
        if result.returncode:
            # Avoid printing SQL text because initialization contains random credentials.
            raise RuntimeError("Private MySQL SQL operation failed (details remain local).")
        return result.stdout.decode("utf-8").strip()

    def check_instance():
        result = sql("SELECT @@datadir;")
        if result.returncode:
            return False
        actual = Path(result.stdout.decode().strip()).resolve()
        if actual != data.resolve():
            raise RuntimeError("Port belongs to another data directory; refusing to use it")
        return True

    def stop_db():
        if check_instance():
            checked_sql("SHUTDOWN;")
            for _ in range(50):
                with socket.socket() as sock:
                    if sock.connect_ex(("127.0.0.1", cfg["port"])) != 0:
                        print("Private MySQL stopped; data preserved.", flush=True)
                        return
                time.sleep(0.2)
            raise RuntimeError("Private database shutdown timed out")
        print("Private MySQL already stopped.", flush=True)

    if args.command == "stop-db":
        stop_db()
        return
    if not check_instance():
        with socket.socket() as sock:
            if sock.connect_ex(("127.0.0.1", cfg["port"])) == 0:
                raise RuntimeError("Private MySQL port occupied; no existing service will be touched")
        first = not cfg["initialized"]
        if first:
            if data.exists():
                raise RuntimeError("Incomplete initialization: preserve data and inspect local logs")
            result = subprocess.run([str(mysqld), "--no-defaults", "--initialize-insecure",
                                     f"--basedir={mysqld.parent.parent}", f"--datadir={data}"],
                                    capture_output=True, timeout=90, creationflags=FLAGS)
            (LOCAL / "initialize.log").write_bytes(result.stdout + result.stderr)
            if result.returncode:
                raise RuntimeError("MySQL initialization failed; inspect .local/mysql-dev/initialize.log")
        with (LOCAL / "console.log").open("ab") as log:
            proc = subprocess.Popen([str(mysqld), "--no-defaults", f"--basedir={mysqld.parent.parent}",
                                     f"--datadir={data}", "--bind-address=127.0.0.1", f"--port={cfg['port']}",
                                     "--mysqlx=OFF", "--skip-log-bin", f"--log-error={LOCAL / 'server-error.log'}"],
                                    stdout=log, stderr=subprocess.STDOUT, creationflags=FLAGS)
        try:
            deadline = time.monotonic() + 60
            while time.monotonic() < deadline:
                if proc.poll() is not None:
                    raise RuntimeError("Private MySQL exited; inspect server-error.log")
                if sql("SELECT 1;", initial=first).returncode == 0:
                    break
                time.sleep(0.5)
            else:
                raise RuntimeError("Private MySQL startup timed out")
            if first:
                checked_sql(f"ALTER USER 'root'@'localhost' IDENTIFIED BY '{cfg['rootPassword']}';", initial=True)
                ddl = (ROOT / "database/001-schema.sql").read_text(encoding="utf-8")
                demo = (ROOT / "database/002-demo-data.sql").read_text(encoding="utf-8")
                for database in ["campus_stationery", "campus_stationery_test"]:
                    checked_sql(f"CREATE DATABASE {database} CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci; USE {database};\n" + ddl + "\n" + demo, timeout=30)
                checked_sql(f"CREATE USER 'stationery_app'@'127.0.0.1' IDENTIFIED BY '{cfg['appPassword']}'; GRANT SELECT,INSERT,UPDATE,DELETE ON campus_stationery.* TO 'stationery_app'@'127.0.0.1'; GRANT ALL PRIVILEGES ON campus_stationery_test.* TO 'stationery_app'@'127.0.0.1';")
                cfg["initialized"] = True
                CREDENTIALS.write_text(json.dumps(cfg), encoding="utf-8")
        except BaseException:
            if proc.poll() is None:
                proc.terminate()
                proc.wait(timeout=15)
            raise
    if not check_instance():
        raise RuntimeError("Private instance could not be verified")
    migration = (ROOT / "database/003-customer-product-views.sql").read_text(encoding="utf-8")
    for database in ("campus_stationery", "campus_stationery_test"):
        checked_sql(f"USE {database};\n" + migration, timeout=30)
    print(f"Private MySQL ready on 127.0.0.1:{cfg['port']}; schema and demo data preserved.", flush=True)
    if args.command == "prepare":
        return

    env = os.environ.copy()
    url = f"jdbc:mysql://127.0.0.1:{cfg['port']}/{{}}?connectionTimeZone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false&characterEncoding=UTF-8"
    env.update(DB_URL=url.format("campus_stationery"), DB_USERNAME="stationery_app", DB_PASSWORD=cfg["appPassword"],
               TEST_DB_URL=url.format("campus_stationery_test"), TEST_DB_USERNAME="stationery_app", TEST_DB_PASSWORD=cfg["appPassword"],
               SPRING_PROFILES_ACTIVE="local")
    # The loopback-only configuration above is for local development, not deployment.
    jar = BACKEND / "target/stationery-backend-0.1.0-SNAPSHOT.jar"
    if args.command in ("test", "verify", "verify-auth", "verify-cart", "verify-order", "verify-lifecycle"):
        maven = shutil.which("mvn")
        if not maven:
            raise RuntimeError("mvn not found")
        built = subprocess.run([maven, "-B", "-ntp", f"-Dmaven.repo.local={ROOT / '.local/maven-repository'}", "verify"],
                               cwd=BACKEND, env=env, creationflags=FLAGS)
        if built.returncode:
            if args.command in ("verify", "verify-auth", "verify-cart", "verify-order", "verify-lifecycle"):
                stop_db()
            raise SystemExit(built.returncode)
    if args.command == "test":
        return
    if not jar.exists():
        raise RuntimeError("Package not found. Run test or verify first.")
    if args.command == "run":
        try:
            subprocess.run([shutil.which("java"), "-Dfile.encoding=UTF-8", "-jar", str(jar)],
                           cwd=BACKEND, env=env, creationflags=FLAGS, check=True)
        finally:
            stop_db()
        return

    if args.command in ("verify-auth", "verify-cart", "verify-order", "verify-lifecycle"):
        env["DB_URL"] = env["TEST_DB_URL"]
        env["PAYMENT_MODE"] = "mock"
    env["SERVER_PORT"] = str(free_port())
    with (ROOT / ".local/backend-startup.log").open("wb") as log:
        app = subprocess.Popen([shutil.which("java"), "-Dfile.encoding=UTF-8", "-jar", str(jar)],
                               cwd=BACKEND, env=env, stdout=log, stderr=subprocess.STDOUT, creationflags=FLAGS)
    evidence = {"scope": "catalog, accounts, cart, orders and mock payment/cancellation" if args.command == "verify-lifecycle" else "catalog, security, accounts, cart and order creation" if args.command == "verify-order" else "catalog, security, accounts and cart" if args.command == "verify-cart" else "catalog, security and accounts" if args.command == "verify-auth" else "catalog and security", "checks": []}
    try:
        deadline = time.monotonic() + 60
        while time.monotonic() < deadline:
            if app.poll() is not None:
                raise RuntimeError("Backend exited; inspect .local/backend-startup.log")
            text = (ROOT / ".local/backend-startup.log").read_text(encoding="utf-8", errors="replace")
            if "数据库连接验证成功" in text:
                break
            time.sleep(0.5)
        else:
            raise RuntimeError("Backend database startup check timed out")
        evidence["checks"].append({"name": "packaged application connects to isolated MySQL", "passed": True})
        opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
        search = "/api/products?" + urllib.parse.urlencode({"keyword": "横线笔记本", "categoryId": "2"})
        cases = [
            ("/api/categories", 200, lambda b: len(b.get("items", [])) == 5),
            ("/api/products", 200, lambda b: b.get("total") == 16 and len(b.get("items", [])) == 10),
            ("/api/products?page=2", 200, lambda b: b.get("total") == 16 and len(b.get("items", [])) == 6),
            (search, 200, lambda b: b.get("total") == 2),
            ("/api/products/105", 200, lambda b: b.get("id") == "105" and b.get("price") == "12.50"),
            ("/api/products/104", 404, lambda b: b.get("code") == "RESOURCE_NOT_FOUND"),
            ("/api/products/0", 400, lambda b: b.get("code") == "VALIDATION_ERROR"),
            ("/api/products?size=51", 400, lambda b: b.get("code") == "VALIDATION_ERROR"),
            ("/api/admin/products", 401, lambda b: b.get("code") == "UNAUTHENTICATED"),
            ("/api/unplanned", 401, lambda b: b.get("code") == "UNAUTHENTICATED"),
        ]
        for path, status, validate in cases:
            try:
                response = opener.open(f"http://127.0.0.1:{env['SERVER_PORT']}{path}", timeout=5)
            except urllib.error.HTTPError as error:
                response = error
            body = json.loads(response.read().decode("utf-8"))
            passed = response.code == status and validate(body)
            evidence["checks"].append({"path": path, "expectedStatus": status, "actualStatus": response.code,
                                       "response": body, "passed": passed})
            if not passed:
                raise RuntimeError("Unexpected HTTP foundation result for " + path)
        if args.command in ("verify-auth", "verify-cart", "verify-order", "verify-lifecycle"):
            from verify_auth_http import verify_auth
            def cleanup_account(username):
                # username is generated by this verifier; never accept an arbitrary SQL identifier.
                if not username.startswith("http_") or not all(c in "0123456789abcdef" for c in username[5:]) or len(username) != 15:
                    raise RuntimeError("Unexpected test account name")
                checked_sql("USE campus_stationery_test; START TRANSACTION; "
                            "UPDATE product p JOIN (SELECT oi.product_id,SUM(oi.quantity) quantity FROM order_item oi JOIN orders o ON o.id=oi.order_id JOIN app_user u ON u.id=o.user_id WHERE u.username='" + username + "' AND o.status!='CANCELLED' GROUP BY oi.product_id) q ON q.product_id=p.id SET p.stock=p.stock+q.quantity; "
                            "DELETE oi FROM order_item oi JOIN orders o ON o.id=oi.order_id JOIN app_user u ON u.id=o.user_id WHERE u.username='" + username + "'; "
                            "DELETE FROM orders WHERE user_id=(SELECT id FROM app_user WHERE username='" + username + "'); "
                            "DELETE FROM cart_item WHERE user_id=(SELECT id FROM app_user WHERE username='" + username + "'); "
                            "DELETE FROM app_user WHERE username='" + username + "'; COMMIT;")
            verify_auth(f"http://127.0.0.1:{env['SERVER_PORT']}", evidence["checks"],
                        cleanup_account, include_cart=args.command in ("verify-cart", "verify-order", "verify-lifecycle"), include_order=args.command in ("verify-order", "verify-lifecycle"), include_lifecycle=args.command == "verify-lifecycle")
            evidence["testAccountRemoved"] = True
        print(f"PASS: packaged startup and {len(evidence['checks']) - 1} runtime checks.", flush=True)
    finally:
        app.terminate()
        app.wait(timeout=20)
        stop_db()
        evidence["processesStopped"] = True
        report = ROOT / ("docs/evidence/backend-order-lifecycle.json" if args.command == "verify-lifecycle" else "docs/evidence/backend-order.json" if args.command == "verify-order" else "docs/evidence/backend-cart.json" if args.command == "verify-cart" else "docs/evidence/backend-auth.json" if args.command == "verify-auth" else "docs/evidence/backend-catalog.json")
        report.parent.mkdir(parents=True, exist_ok=True)
        report.write_text(json.dumps(evidence, ensure_ascii=False, indent=2), encoding="utf-8")


if __name__ == "__main__":
    main()
