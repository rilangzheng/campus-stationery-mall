"""Validate schema in a private local MySQL instance; never uses existing services.

Only Python's standard library and installed mysql/mysqld binaries are required.
Instance files remain under .local/mysql-validation; the server is stopped on exit.
"""
import argparse
import concurrent.futures
import datetime as dt
import json
import os
from pathlib import Path
import re
import secrets
import shutil
import socket
import subprocess
import time

ROOT = Path(__file__).resolve().parents[1]
SCHEMA = ROOT / "database/001-schema.sql"
TABLES = {"app_user", "category", "product", "cart_item", "orders", "order_item", "email_notification"}
NOW = "'2026-10-09 20:00:00.000'"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check-schema", action="store_true", help="Only check schema file presence")
    parser.add_argument("--demo-data", action="store_true", help="Also validate demo data in a separate fresh database")
    args = parser.parse_args()
    if not SCHEMA.is_file():
        raise SystemExit("FAIL: database/001-schema.sql does not exist")
    if args.check_schema:
        print("PASS: schema file exists")
        return
    demo_path = ROOT / "database/002-demo-data.sql"
    if args.demo_data and not demo_path.is_file():
        raise SystemExit("FAIL: database/002-demo-data.sql does not exist")

    mysql = shutil.which("mysql")
    if not mysql:
        raise SystemExit("mysql executable not found on PATH")
    mysqld = Path(mysql).with_name("mysqld.exe" if os.name == "nt" else "mysqld")
    if not mysqld.is_file():
        raise SystemExit("mysqld executable not found next to mysql")
    run_id = dt.datetime.now().strftime("%Y%m%d-%H%M%S") + "-" + secrets.token_hex(3)
    run_dir = ROOT / ".local/mysql-validation" / run_id
    data_dir = run_dir / "data"
    run_dir.mkdir(parents=True)
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    password = secrets.token_hex(24)
    env = os.environ.copy()
    env["MYSQL_PWD"] = password
    flags = subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0
    base = [mysql, "--no-defaults", "--protocol=TCP", "--host=127.0.0.1",
            f"--port={port}", "--user=root", "--connect-timeout=3",
            "--default-character-set=utf8mb4", "--batch", "--raw", "--skip-column-names"]
    results = []
    server = None
    output_handle = None
    report = {"runId": run_id, "instance": "private mysqld; no existing service used",
              "port": port, "database": "campus_stationery_test", "results": results}

    def sql(statement, *, database=True, timeout=30, auth=True):
        prefix = "SET SESSION time_zone='+08:00'; SET SESSION sql_mode='STRICT_ALL_TABLES,NO_ENGINE_SUBSTITUTION';\n"
        cmd = base + (["campus_stationery_test"] if database else [])
        child_env = env.copy()
        if not auth:
            child_env.pop("MYSQL_PWD", None)
        return subprocess.run(cmd, input=(prefix + statement).encode("utf-8"),
                              capture_output=True, env=child_env, timeout=timeout, creationflags=flags)

    def execute(statement):
        result = sql(statement)
        if result.returncode:
            raise RuntimeError(result.stderr.decode("utf-8", errors="replace"))
        return result.stdout.decode("utf-8").strip()

    def record(name, passed, detail):
        results.append({"name": name, "passed": bool(passed), "detail": detail})
        print(("PASS" if passed else "FAIL") + ": " + name, flush=True)

    def reject(name, statement, errno):
        result = sql("START TRANSACTION;\n" + statement + ";\nROLLBACK;")
        stderr = result.stderr.decode("utf-8", errors="replace")
        match = re.search(r"ERROR (\d+)", stderr)
        actual = int(match.group(1)) if match else None
        record(name, result.returncode != 0 and actual == errno,
               {"expectedError": errno, "actualError": actual, "message": stderr.strip()})

    try:
        init = subprocess.run([str(mysqld), "--no-defaults", "--initialize-insecure",
                               f"--basedir={mysqld.parent.parent}", f"--datadir={data_dir}"],
                              capture_output=True, creationflags=flags, timeout=90)
        (run_dir / "initialize.log").write_bytes(init.stdout + init.stderr)
        if init.returncode:
            raise RuntimeError("Private MySQL initialization failed; inspect initialize.log")
        output_handle = (run_dir / "server-console.log").open("wb")
        server = subprocess.Popen([str(mysqld), "--no-defaults",
                                   f"--basedir={mysqld.parent.parent}", f"--datadir={data_dir}",
                                   "--bind-address=127.0.0.1", f"--port={port}", "--mysqlx=OFF",
                                   "--skip-log-bin", f"--log-error={run_dir / 'server-error.log'}"],
                                  stdout=output_handle, stderr=subprocess.STDOUT, creationflags=flags)
        deadline = time.monotonic() + 60
        while time.monotonic() < deadline:
            if server.poll() is not None:
                raise RuntimeError("Private MySQL exited; inspect server-error.log")
            ready = sql("SELECT 1;", database=False, auth=False)
            if ready.returncode == 0:
                break
            time.sleep(0.5)
        else:
            raise RuntimeError("Private MySQL startup timed out")
        # Random generated credential never appears in command-line arguments or reports.
        changed = sql(f"ALTER USER 'root'@'localhost' IDENTIFIED BY '{password}';",
                      database=False, auth=False)
        if changed.returncode:
            raise RuntimeError("Could not secure private instance")
        created = sql("CREATE DATABASE campus_stationery_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;",
                      database=False)
        if created.returncode:
            raise RuntimeError(created.stderr.decode("utf-8", errors="replace"))
        report["mysqlVersion"] = execute("SELECT VERSION();")
        execute(SCHEMA.read_text(encoding="utf-8"))
        actual_tables = set(execute("SHOW TABLES;").splitlines())
        record("seven expected tables", actual_tables == TABLES, sorted(actual_tables))
        metadata = execute("SELECT TABLE_NAME,CONSTRAINT_NAME,CONSTRAINT_TYPE FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA=DATABASE() ORDER BY TABLE_NAME,CONSTRAINT_NAME;")
        report["constraints"] = metadata.splitlines()
        check_rows = execute("SELECT CONSTRAINT_NAME,ENFORCED FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA=DATABASE() AND CONSTRAINT_TYPE='CHECK';").splitlines()
        expected_checks = set(re.findall(r"CONSTRAINT\s+(ck_\w+)\s+CHECK", SCHEMA.read_text(encoding="utf-8"), re.I))
        actual_checks = {row.split("\t")[0] for row in check_rows}
        record("all declared CHECK constraints enforced", actual_checks == expected_checks and
               all(row.endswith("\tYES") for row in check_rows), {"count": len(check_rows), "rows": check_rows})
        fk = execute("SELECT COUNT(*) FROM information_schema.REFERENTIAL_CONSTRAINTS WHERE CONSTRAINT_SCHEMA=DATABASE() AND DELETE_RULE='RESTRICT' AND UPDATE_RULE='RESTRICT';")
        record("seven restrictive foreign keys", fk == "7", fk)
        expected_indexes = set(re.findall(r"(?:UNIQUE KEY|KEY)\s+((?:uk_|idx_)\w+)\s*\(", SCHEMA.read_text(encoding="utf-8"), re.I))
        actual_indexes = set(execute("SELECT DISTINCT INDEX_NAME FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND INDEX_NAME <> 'PRIMARY';").splitlines())
        record("declared unique and query indexes exist", expected_indexes <= actual_indexes, sorted(actual_indexes))
        ddl = "\n\n".join(execute(f"SHOW CREATE TABLE {table};") for table in sorted(TABLES))
        (run_dir / "show-create-tables.txt").write_text(ddl, encoding="utf-8")

        execute(f"INSERT INTO app_user(id,username,email,password_hash,role,created_at,updated_at) VALUES(1,'student01','student01@example.com','fixture-hash-not-for-login','CUSTOMER',{NOW},{NOW}),(2,'student02','student02@example.com','fixture-hash-not-for-login','CUSTOMER',{NOW},{NOW}); INSERT INTO category(id,name,sort_order,created_at,updated_at) VALUES(1,'纸品本册',1,{NOW},{NOW}); INSERT INTO product(id,category_id,name,specification,description,price,stock,status,created_at,updated_at) VALUES(101,1,'校园横线笔记本','A5/80页','测试商品',12.50,30,'ON_SALE',{NOW},{NOW}),(102,1,'库存竞争商品','单件','测试商品',1.00,1,'ON_SALE',{NOW},{NOW}); INSERT INTO cart_item(id,user_id,product_id,quantity,created_at,updated_at) VALUES(1,1,101,2,{NOW},{NOW}); INSERT INTO orders(id,order_no,user_id,request_key,request_hash,total_amount,receiver_name,receiver_phone,receiver_address,notification_email,created_at,updated_at) VALUES(1001,'ab52b7b42a0d4461a3ff52e69f4e8823',1,'f4102a0e-7f1a-4ab7-b038-0f69afda91cb',REPEAT('a',64),25.00,'演示顾客','00000000000','校园演示地址','student01@example.com',{NOW},{NOW}); INSERT INTO order_item(id,order_id,product_id,product_name,specification,unit_price,quantity,line_total) VALUES(2001,1001,101,'校园横线笔记本','A5/80页',12.50,2,25.00); INSERT INTO email_notification(id,order_id,recipient,subject,body,next_attempt_at,created_at,updated_at) VALUES(3001,1001,'student01@example.com','测试通知','仅数据库测试',{NOW},{NOW},{NOW});")
        record("valid fixture data and Chinese roundtrip", execute("SELECT name FROM product WHERE id=101;") == "校园横线笔记本", "seven tables accept valid values")

        user_template = f"INSERT INTO app_user(username,email,password_hash,role,created_at,updated_at) VALUES(%s,%s,'test-hash',%s,{NOW},{NOW})"
        reject("duplicate username", user_template % ("'student01'", "'new@example.com'", "'CUSTOMER'"), 1062)
        reject("duplicate email", user_template % ("'newuser'", "'student01@example.com'", "'CUSTOMER'"), 1062)
        reject("invalid role", "UPDATE app_user SET role='ROOT' WHERE id=1", 3819)
        reject("enum values are case sensitive", "UPDATE app_user SET role='customer' WHERE id=1", 3819)
        reject("missing required username", "UPDATE app_user SET username=NULL WHERE id=1", 1048)
        reject("negative category sort", "UPDATE category SET sort_order=-1 WHERE id=1", 3819)
        reject("category sort upper limit", "UPDATE category SET sort_order=10000 WHERE id=1", 3819)
        reject("duplicate category", f"INSERT INTO category(name,created_at,updated_at) VALUES('纸品本册',{NOW},{NOW})", 1062)
        reject("product category must exist", "UPDATE product SET category_id=99999 WHERE id=101", 1452)
        reject("category with product cannot be deleted", "DELETE FROM category WHERE id=1", 1451)
        for name, assignment in [("negative stock", "stock=-1"), ("stock upper limit", "stock=1000001"),
                                 ("zero price", "price=0"), ("negative price", "price=-0.01"),
                                 ("invalid product state", "status='AVAILABLE'")]:
            reject(name, f"UPDATE product SET {assignment} WHERE id=101", 3819)
        reject("price overflow rejected in strict mode", "UPDATE product SET price=100000000.00 WHERE id=101", 1264)
        reject("cart unique user and product", f"INSERT INTO cart_item(user_id,product_id,quantity,created_at,updated_at) VALUES(1,101,1,{NOW},{NOW})", 1062)
        reject("cart user must exist", "UPDATE cart_item SET user_id=99999 WHERE id=1", 1452)
        reject("cart product must exist", "UPDATE cart_item SET product_id=99999 WHERE id=1", 1452)
        for quantity in [0, -1, 100]:
            reject(f"cart quantity {quantity}", f"UPDATE cart_item SET quantity={quantity} WHERE id=1", 3819)
        reject("order customer must exist", "UPDATE orders SET user_id=99999 WHERE id=1001", 1452)
        reject("customer with order cannot be deleted", "DELETE FROM app_user WHERE id=1", 1451)
        reject("order amount positive", "UPDATE orders SET total_amount=0 WHERE id=1001", 3819)
        reject("invalid order state", "UPDATE orders SET status='REFUNDED' WHERE id=1001", 3819)
        for name, assignment in [("paid requires method and time", "status='PAID'"),
                                 ("NULL method cannot bypass CHECK", f"status='PAID',paid_at={NOW}"),
                                 ("pending cannot contain payment", "payment_method='MOCK'"),
                                 ("cancelled requires time", "status='CANCELLED'"),
                                 ("cancelled cannot be paid", f"status='CANCELLED',cancelled_at={NOW},paid_at={NOW},payment_method='MOCK'"),
                                 ("shipped requires shipment time", f"status='SHIPPED',payment_method='MOCK',paid_at={NOW}"),
                                 ("completed requires completion time", f"status='COMPLETED',payment_method='MOCK',paid_at={NOW},shipped_at={NOW}"),
                                 ("real payment not accepted", f"status='PAID',payment_method='CARD',paid_at={NOW}")]:
            reject(name, f"UPDATE orders SET {assignment} WHERE id=1001", 3819)
        order_copy = "INSERT INTO orders(order_no,user_id,request_key,request_hash,total_amount,receiver_name,receiver_phone,receiver_address,notification_email,created_at,updated_at) SELECT %s,user_id,%s,request_hash,total_amount,receiver_name,receiver_phone,receiver_address,notification_email,created_at,updated_at FROM orders WHERE id=1001"
        reject("duplicate order number", order_copy % ("order_no", "'a4102a0e-7f1a-4ab7-b038-0f69afda91cb'"), 1062)
        reject("duplicate per-user request key", order_copy % ("REPEAT('b',32)", "request_key"), 1062)
        reject("item order must exist", "UPDATE order_item SET order_id=99999 WHERE id=2001", 1452)
        reject("item product must exist", "UPDATE order_item SET product_id=99999 WHERE id=2001", 1452)
        reject("duplicate order item product", "INSERT INTO order_item(order_id,product_id,product_name,specification,unit_price,quantity,line_total) SELECT order_id,product_id,product_name,specification,unit_price,quantity,line_total FROM order_item WHERE id=2001", 1062)
        for name, assignment in [("item quantity zero", "quantity=0"), ("item quantity upper limit", "quantity=100"),
                                 ("item price positive", "unit_price=0,line_total=0"), ("item total must match", "line_total=24.99")]:
            reject(name, f"UPDATE order_item SET {assignment} WHERE id=2001", 3819)
        reject("referenced product cannot be deleted", "DELETE FROM product WHERE id=101", 1451)
        reject("order with details cannot be deleted", "DELETE FROM orders WHERE id=1001", 1451)
        reject("notification order must exist", "UPDATE email_notification SET order_id=99999 WHERE id=3001", 1452)
        reject("unique shipment task", "INSERT INTO email_notification(order_id,recipient,subject,body,next_attempt_at,created_at,updated_at) SELECT order_id,recipient,subject,body,next_attempt_at,created_at,updated_at FROM email_notification WHERE id=3001", 1062)
        for name, assignment in [("notification invalid type", "type='PAYMENT'"), ("notification invalid state", "status='DONE'"),
                                 ("notification negative attempts", "attempts=-1"), ("notification attempt limit", "attempts=4")]:
            reject(name, f"UPDATE email_notification SET {assignment} WHERE id=3001", 3819)

        for state, extra in [("PAID", f"payment_method='MOCK',paid_at={NOW}"),
                             ("SHIPPED", f"payment_method='MOCK',paid_at={NOW},shipped_at={NOW}"),
                             ("COMPLETED", f"payment_method='MOCK',paid_at={NOW},shipped_at={NOW},completed_at={NOW}"),
                             ("CANCELLED", f"cancelled_at={NOW}")]:
            result = sql(f"START TRANSACTION; UPDATE orders SET status='{state}',{extra} WHERE id=1001; SELECT status FROM orders WHERE id=1001; ROLLBACK;")
            record("valid order combination " + state, result.returncode == 0 and result.stdout.decode().strip() == state,
                   result.stderr.decode("utf-8", errors="replace").strip())

        # SQL-level demonstrations only: application Service has not been implemented.
        rolled = sql("START TRANSACTION; UPDATE product SET stock=stock-2 WHERE id=101; UPDATE cart_item SET quantity=0 WHERE id=1; COMMIT;")
        record("constraint failure rolls back earlier writes on disconnect", rolled.returncode != 0 and
               execute("SELECT stock FROM product WHERE id=101;") == "30", "mysql batch stopped on error; connection closure rolled back transaction")
        snapshot = execute("START TRANSACTION; UPDATE product SET name='新版名称',price=99.00 WHERE id=101; SELECT product_name,unit_price FROM order_item WHERE id=2001; ROLLBACK;")
        record("existing order snapshot unchanged", snapshot == "校园横线笔记本\t12.50", snapshot)
        def compete():
            return sql("START TRANSACTION; UPDATE product SET stock=stock-1 WHERE id=102 AND stock>=1; SELECT ROW_COUNT(); DO SLEEP(0.3); COMMIT;")
        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
            jobs = [pool.submit(compete) for _ in range(2)]
            competed = [job.result() for job in jobs]
        counts = sorted(result.stdout.decode().strip() for result in competed)
        record("two connections compete for one stock unit", all(r.returncode == 0 for r in competed) and
               counts == ["0", "1"] and execute("SELECT stock FROM product WHERE id=102;") == "0",
               {"affectedRows": counts, "scope": "conditional SQL update, not application checkout"})
        if args.demo_data:
            execute("CREATE DATABASE campus_stationery_demo_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;")
            report["demoDatabase"] = "campus_stationery_demo_test"
            def demo_sql(statement):
                return sql("USE campus_stationery_demo_test;\n" + statement)
            def demo_execute(statement):
                result = demo_sql(statement)
                if result.returncode:
                    raise RuntimeError(result.stderr.decode("utf-8", errors="replace"))
                return result.stdout.decode("utf-8").strip()
            demo_execute(SCHEMA.read_text(encoding="utf-8"))
            demo_execute(demo_path.read_text(encoding="utf-8"))
            checks = [
                ("demo has five categories", "SELECT COUNT(*) FROM category", "5"),
                ("demo has eighteen products", "SELECT COUNT(*) FROM product", "18"),
                ("demo has sixteen listed products", "SELECT COUNT(*) FROM product WHERE status='ON_SALE'", "16"),
                ("demo has two unlisted products", "SELECT COUNT(*) FROM product WHERE status='OFF_SALE'", "2"),
                ("demo has listed out-of-stock scenario", "SELECT id FROM product WHERE status='ON_SALE' AND stock=0", "107"),
                ("demo has single-stock scenario", "SELECT id FROM product WHERE status='ON_SALE' AND stock=1", "114"),
                ("all demo products have valid categories", "SELECT COUNT(*) FROM product p LEFT JOIN category c ON c.id=p.category_id WHERE c.id IS NULL", "0"),
                ("all demo categories contain products", "SELECT COUNT(DISTINCT category_id) FROM product", "5"),
                ("paper category public query", "SELECT COUNT(*) FROM product WHERE category_id=2 AND status='ON_SALE'", "4"),
                ("keyword query includes two notebook specifications", "SELECT COUNT(*) FROM product WHERE name LIKE '%横线笔记本%' AND status='ON_SALE'", "2"),
                ("public keyword query excludes unlisted product", "SELECT COUNT(*) FROM product WHERE name LIKE '%标签贴%' AND status='ON_SALE'", "0"),
                ("different notebook specifications retained", "SELECT COUNT(DISTINCT specification) FROM product WHERE name='校园横线笔记本'", "2"),
                ("demo Chinese names and exact price", "SELECT name,price FROM product WHERE id=105", "校园横线笔记本\t12.50"),
                ("missing product images use placeholders", "SELECT COUNT(*) FROM product WHERE image_path IS NULL", "18"),
                ("no demonstration credentials or transactions", "SELECT (SELECT COUNT(*) FROM app_user)+(SELECT COUNT(*) FROM cart_item)+(SELECT COUNT(*) FROM orders)+(SELECT COUNT(*) FROM order_item)+(SELECT COUNT(*) FROM email_notification)", "0"),
            ]
            for name, query, expected in checks:
                actual = demo_execute(query + ";")
                record(name, actual == expected, {"expected": expected, "actual": actual})
            # A second import must fail rather than reset an administrator's edited stock.
            demo_execute("UPDATE product SET stock=17 WHERE id=105;")
            repeated = demo_sql(demo_path.read_text(encoding="utf-8"))
            error = re.search(r"ERROR (\d+)", repeated.stderr.decode("utf-8", errors="replace"))
            record("repeat demo import refuses duplicate data and preserves stock", repeated.returncode != 0 and
                   error is not None and error.group(1) == "1062" and demo_execute("SELECT stock FROM product WHERE id=105;") == "17" and
                   demo_execute("SELECT COUNT(*) FROM product;") == "18", "duplicate import rejected; edited stock remains 17")
            inventory = demo_execute("SELECT p.id,c.name,p.name,p.specification,p.price,p.stock,p.status FROM product p JOIN category c ON c.id=p.category_id ORDER BY p.id;")
            report["demoInventory"] = inventory.splitlines()
        report["scope"] = "Real MySQL DDL/constraints and selected SQL transaction demonstrations; no backend, email or HTTP verification."
    except Exception as exc:
        report["fatalError"] = str(exc).replace(password, "<redacted>")
        print("FAIL: " + report["fatalError"], flush=True)
    finally:
        if server is not None and server.poll() is None:
            stopped = sql("SHUTDOWN;", database=False)
            try:
                server.wait(timeout=20)
            except subprocess.TimeoutExpired:
                server.terminate()
                server.wait(timeout=10)
            report["shutdown"] = "private server stopped"
        if output_handle:
            output_handle.close()
        report["passed"] = sum(r["passed"] for r in results)
        report["failed"] = sum(not r["passed"] for r in results)
        report["success"] = bool(results) and report["failed"] == 0 and "fatalError" not in report
        evidence = ROOT / "docs/evidence"
        evidence.mkdir(parents=True, exist_ok=True)
        report_path = evidence / ("mysql-constraints-" + run_id + ".json")
        report_path.write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
        print(f"RESULT: {report['passed']} passed, {report['failed']} failed; report={report_path}", flush=True)
    if not report["success"]:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
