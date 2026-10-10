"""为本项目专用本地MySQL创建管理员；不提升已有账号，不提供默认密码。

先启动 python tools/dev_backend.py run，再运行本命令，按提示输入新账号。
仅用于课程本地演示；密码隐藏输入，通过现有注册接口执行校验及BCrypt哈希。
"""
import getpass
import http.cookiejar
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import urllib.error
import urllib.request

ROOT = Path(__file__).resolve().parents[1]


def create_local_admin(username, email, password):
    if not re.fullmatch(r"[a-z0-9_]{3,20}", username):
        raise ValueError("用户名须为3至20位小写字母、数字或下划线")
    cfg = json.loads((ROOT / '.local/mysql-dev/credentials.json').read_text(encoding='utf-8'))
    env = os.environ.copy()
    env['MYSQL_PWD'] = cfg['rootPassword']
    def sql(statement):
        result = subprocess.run([shutil.which('mysql'), '--no-defaults', '--protocol=TCP', '-h', '127.0.0.1',
            f"--port={cfg['port']}", '-u', 'root', '--default-character-set=utf8mb4', '--batch', '--skip-column-names'],
            input=statement.encode('utf-8'), capture_output=True, env=env, timeout=15,
            creationflags=subprocess.CREATE_NO_WINDOW if os.name=='nt' else 0)
        if result.returncode: raise RuntimeError('本地管理员操作失败，未输出数据库凭据')
        return result.stdout.decode('utf-8').strip()
    if Path(sql('SELECT @@datadir;')).resolve() != (ROOT / '.local/mysql-dev/data').resolve():
        raise RuntimeError('不是本项目专用数据库，停止操作')
    if sql(f"USE campus_stationery; SELECT COUNT(*) FROM app_user WHERE username='{username}';")!='0':
        raise ValueError('本地用户名已存在，请使用新用户名；本工具不提升已有账号')
    # 仅连接本地18080；注册后检查新账号与目标数据库是否一致。
    jar = http.cookiejar.CookieJar()
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), urllib.request.HTTPCookieProcessor(jar))
    base = 'http://127.0.0.1:18080'
    token = json.load(opener.open(base+'/api/auth/csrf',timeout=10))['token']
    request = urllib.request.Request(base+'/api/auth/register', data=json.dumps({'username':username,'email':email,'password':password}).encode(),
        headers={'Content-Type':'application/json','X-CSRF-TOKEN':token}, method='POST')
    try:
        with opener.open(request,timeout=10) as response:
            account = json.load(response)
    except urllib.error.HTTPError as error:
        raise ValueError(json.load(error).get('message','注册失败')) from None
    account_id = account['id']
    if not re.fullmatch(r'[1-9]\d{0,18}',account_id):raise RuntimeError('注册返回ID不合法')
    # 同时匹配接口返回ID、新注册用户名及CUSTOMER角色，绝不提权既有账号。
    changed = sql(f"USE campus_stationery; START TRANSACTION; UPDATE app_user SET role='ADMIN',updated_at=NOW(3) WHERE id={account_id} AND username='{username}' AND role='CUSTOMER'; SELECT ROW_COUNT(); COMMIT;")
    if changed!='1':raise RuntimeError('注册完成，但目标库账号不一致；未创建管理员，请检查本地后端配置')
    return username


if __name__ == '__main__':
    try:
        username = input('新管理员用户名：').strip().lower()
        email = input('邮箱：').strip().lower()
        password = getpass.getpass('密码（8至64位，不含空格）：')
        if password != getpass.getpass('再次输入密码：'):raise ValueError('两次密码不一致')
        create_local_admin(username,email,password)
        print('本地管理员已创建，请使用该账号在商城登录。密码未写入文件。')
    except (ValueError,RuntimeError) as error:
        raise SystemExit(str(error))
