"""Loopback-only SMTP capture and mailbox viewer for course demonstrations.
No external delivery; messages stay in ignored .local/mailbox.
Create .local/mailbox/reject to simulate an SMTP 451 temporary failure.
"""
from pathlib import Path
from email import policy
from email.parser import BytesParser
from http.server import ThreadingHTTPServer, BaseHTTPRequestHandler
import socketserver, threading, json, html, datetime, uuid
ROOT=Path(__file__).resolve().parents[1]
DIR=ROOT/'.local/mailbox'
DIR.mkdir(parents=True,exist_ok=True)
LOCK=threading.Lock()
MESSAGES=[]
class SMTP(socketserver.StreamRequestHandler):
 def handle(self):
  self.connection.settimeout(30)
  def reply(s): self.wfile.write((s+'\r\n').encode());self.wfile.flush()
  reply('220 localhost course mailbox')
  while True:
   line=self.rfile.readline(8192)
   if not line: return
   cmd=line.decode(errors='replace').strip().split(' ',1)[0].upper()
   if cmd=='EHLO':reply('250-localhost\r\n250 8BITMIME')
   elif cmd in ('HELO','MAIL','RCPT','NOOP','RSET'):reply('250 OK')
   elif cmd=='QUIT':reply('221 Bye');return
   elif cmd=='DATA':
    if (DIR/'reject').exists():reply('451 local test failure');continue
    reply('354 End with dot');body=bytearray()
    while True:
     part=self.rfile.readline(65536)
     if part in (b'.\r\n',b'.\n'):break
     if not part:return
     if part.startswith(b'..'):part=part[1:]
     body.extend(part)
     if len(body)>1024*1024:reply('552 Message too large');return
    msg=BytesParser(policy=policy.default).parsebytes(bytes(body))
    content=msg.get_body(preferencelist=('plain',)) if msg.is_multipart() else msg
    item={'id':str(uuid.uuid4()),'receivedAt':datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=8))).isoformat(),'to':str(msg['To']),'subject':str(msg['Subject']),'body':content.get_content()}
    with LOCK:
     MESSAGES.append(item);(DIR/'messages.json').write_text(json.dumps(MESSAGES,ensure_ascii=False,indent=2),encoding='utf-8')
    reply('250 Captured locally')
   else:reply('502 Unsupported')
class Viewer(BaseHTTPRequestHandler):
 def log_message(self,*args):pass
 def do_GET(self):
  with LOCK:items=list(MESSAGES)
  if self.path=='/api/messages':data=json.dumps(items,ensure_ascii=False).encode();kind='application/json; charset=utf-8'
  else:
   cards=''.join('<article><h2>'+html.escape(x['subject'])+'</h2><p>收件人：'+html.escape(x['to'])+'</p><p>'+html.escape(x['receivedAt'])+'</p><pre>'+html.escape(x['body'])+'</pre></article>' for x in reversed(items))
   data=('<!doctype html><meta charset="utf-8"><title>校园商城本地测试邮箱</title><style>body{font-family:system-ui;background:#eef3f8;color:#20364b;margin:40px auto;max-width:900px}article{background:white;padding:24px;margin:20px 0;border-radius:12px}pre{white-space:pre-wrap;font:inherit}</style><h1>校园商城 · 本地测试邮箱</h1><p>邮件仅捕获于本机，用于课程实验；未投递到真实邮箱。</p>'+cards).encode();kind='text/html; charset=utf-8'
  self.send_response(200);self.send_header('Content-Type',kind);self.send_header('Content-Length',str(len(data)));self.end_headers();self.wfile.write(data)
class Server(socketserver.ThreadingTCPServer):allow_reuse_address=True;daemon_threads=True
if __name__=='__main__':
 smtp=Server(('127.0.0.1',1025),SMTP);threading.Thread(target=smtp.serve_forever,daemon=True).start()
 print('Local SMTP: 127.0.0.1:1025; viewer: http://127.0.0.1:8025',flush=True)
 try:ThreadingHTTPServer(('127.0.0.1',8025),Viewer).serve_forever()
 except KeyboardInterrupt:pass
 finally:smtp.shutdown();smtp.server_close()
