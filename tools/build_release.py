"""Build a whitelist-only deployment zip under ignored .local/releases.
Default runs backend real-MySQL tests/package and frontend build.
--from-built explicitly reuses existing outputs; it does not verify freshness.
"""
from pathlib import Path
import argparse,datetime,hashlib,json,os,shutil,subprocess,zipfile
ROOT=Path(__file__).resolve().parents[1]
FIXED={
 'backend/target/stationery-backend-0.1.0-SNAPSHOT.jar':'backend/app.jar',
 'deploy/backend.env.example':'deploy/backend.env.example',
 'deploy/nginx.conf.example':'deploy/nginx.conf.example',
 'deploy/campus-stationery.service':'deploy/campus-stationery.service',
 'deploy/backup.sh':'deploy/backup.sh',
 'deploy/certbot-nginx-renew-hook.sh':'deploy/certbot-nginx-renew-hook.sh',
 'database/001-schema.sql':'database/001-schema.sql',
 'database/002-demo-data.sql':'database/002-demo-data.sql',
 'database/003-customer-product-views.sql':'database/003-customer-product-views.sql',
 'docs/33-部署准备与上线操作.md':'docs/33-部署准备与上线操作.md',
}
def collect_files(root):
 root=Path(root).resolve();result=[]
 for source,target in FIXED.items():
  p=root/source
  if not p.is_file() or p.is_symlink() or not p.resolve().is_relative_to(root):raise ValueError('缺少部署文件或路径不安全：'+source)
  result.append((p,target))
 dist=root/'frontend/dist'
 if not (dist/'index.html').is_file():raise ValueError('缺少前端index.html，请先构建')
 for p in sorted(dist.rglob('*')):
  if p.is_symlink():raise ValueError('不允许前端符号链接')
  if not p.is_file():continue
  relative=p.relative_to(dist)
  if not p.resolve().is_relative_to(dist.resolve()) or (relative.as_posix()!='index.html' and (relative.parts[0]!='assets' or p.suffix not in {'.js','.css','.png','.jpg','.webp','.svg','.woff','.woff2','.ico'})):raise ValueError('前端构建包含非白名单文件：'+str(relative))
  result.append((p,'frontend/'+relative.as_posix()))
 return result

def write_payload(archive,target,data):
 # Linux解压后应用/Nginx用户能读取root所有的版本文件，真实配置不进入包。
 entry=zipfile.ZipInfo(target);entry.create_system=3;entry.external_attr=0o100644 << 16;entry.compress_type=zipfile.ZIP_DEFLATED
 archive.writestr(entry,data)

def main():
 parser=argparse.ArgumentParser(description='生成校园商城部署包，不包含真实配置或数据')
 parser.add_argument('--from-built',action='store_true');args=parser.parse_args()
 if not args.from_built:
  subprocess.run([shutil.which('python') or 'python',str(ROOT/'tools/dev_backend.py'),'test'],cwd=ROOT,check=True)
  subprocess.run([shutil.which('npm'), 'run','build'],cwd=ROOT/'frontend',check=True)
 commit=subprocess.check_output(['git','rev-parse','HEAD'],cwd=ROOT,text=True).strip()
 files=collect_files(ROOT)
 label=datetime.datetime.now(datetime.timezone.utc).strftime('%Y%m%dT%H%M%S%fZ')+'-'+commit[:8]
 out=ROOT/'.local/releases'/label;out.mkdir(parents=True,exist_ok=False)
 artifact=out/'campus-stationery.zip'
 manifest={'builtAtUtc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'sourceCommit':commit,'workingTreeDirty':bool(subprocess.check_output(['git','status','--porcelain'],cwd=ROOT)),'verification':'reused outputs, no freshness guarantee' if args.from_built else 'backend tests/package and frontend build in this command','files':[]}
 with zipfile.ZipFile(artifact,'w',zipfile.ZIP_DEFLATED) as archive:
  for source,target in files:
   data=source.read_bytes();write_payload(archive,target,data);manifest['files'].append({'path':target,'bytes':len(data),'sha256':hashlib.sha256(data).hexdigest()})
  write_payload(archive,'manifest.json',json.dumps(manifest,ensure_ascii=False,indent=2).encode())
 (out/'manifest.json').write_bytes(json.dumps(manifest,ensure_ascii=False,indent=2).encode())
 sha=hashlib.sha256(artifact.read_bytes()).hexdigest()
 (out/'SHA256SUMS').write_bytes((sha+'  campus-stationery.zip\n').encode())
 print('部署包：'+str(artifact));print('白名单文件：'+str(len(files)));print('SHA256：'+sha)
if __name__=='__main__':main()
