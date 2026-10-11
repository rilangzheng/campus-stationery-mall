#!/bin/sh
# 由 Certbot 成功续期后以 root 执行；先校验再重载证书。
set -eu
/usr/sbin/nginx -t
/usr/bin/systemctl reload nginx
