import importlib.util,unittest,tempfile,zipfile
from pathlib import Path
spec=importlib.util.spec_from_file_location('release',Path(__file__).resolve().parents[1]/'build_release.py')
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
class ReleaseTests(unittest.TestCase):
 def fixture(self,root):
  for n in ['backend/target/stationery-backend-0.1.0-SNAPSHOT.jar','frontend/dist/index.html','frontend/dist/assets/main.js','deploy/backend.env.example','deploy/nginx.conf.example','deploy/campus-stationery.service','deploy/backup.sh','deploy/certbot-nginx-renew-hook.sh','database/001-schema.sql','database/002-demo-data.sql','database/003-customer-product-views.sql','docs/33-部署准备与上线操作.md']:
   p=root/n;p.parent.mkdir(parents=True,exist_ok=True);p.write_text('fixture',encoding='utf-8')
  for n in ['.local/mysql-dev/credentials.json','frontend/node_modules/password.txt','deploy/backend.env','database/data.dump','backend/target/secret.log']:
   p=root/n;p.parent.mkdir(parents=True,exist_ok=True);p.write_text('secret',encoding='utf-8')
 def test_only_release_allowlist(self):
  with tempfile.TemporaryDirectory() as d:
   root=Path(d);self.fixture(root);files=module.collect_files(root);names=[n for _,n in files]
   self.assertIn('backend/app.jar',names);self.assertIn('frontend/assets/main.js',names)
   self.assertTrue(all('secret' not in p.read_text() for p,_ in files));self.assertNotIn('deploy/backend.env',names);self.assertIn('deploy/certbot-nginx-renew-hook.sh',names)
   self.assertIn('database/003-customer-product-views.sql', names)
   self.assertEqual(len(names),12)
 def test_zip_files_readable_by_service_account(self):
  import io
  data=io.BytesIO()
  with zipfile.ZipFile(data,'w') as archive:module.write_payload(archive,'backend/app.jar',b'fixture')
  with zipfile.ZipFile(data) as archive:
   entry=archive.getinfo('backend/app.jar');self.assertEqual(entry.create_system,3);self.assertEqual((entry.external_attr >> 16)&0o777,0o644)
 def test_missing_frontend_fails(self):
  with tempfile.TemporaryDirectory() as d:
   root=Path(d);self.fixture(root);(root/'frontend/dist/index.html').unlink()
   with self.assertRaises(ValueError):module.collect_files(root)
 def test_unexpected_frontend_file_fails(self):
  with tempfile.TemporaryDirectory() as d:
   root=Path(d);self.fixture(root);(root/'frontend/dist/private.env').write_text('secret')
   with self.assertRaises(ValueError):module.collect_files(root)
if __name__=='__main__':unittest.main()
