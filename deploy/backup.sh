#!/usr/bin/env bash
# 在Linux服务器以root运行；凭据只读/root可见的MySQL option file。
set -euo pipefail
umask 077
[[ $(id -u) == 0 ]] || { echo '请以root运行备份'; exit 1; }
exec 9>/run/lock/campus-stationery-backup.lock
flock -n 9 || { echo '已有备份正在运行'; exit 1; }
mysql_config=/etc/campus-stationery/backup.cnf
backup_root=/var/backups/campus-stationery
images=/var/lib/campus-stationery/products
[[ -f "$mysql_config" && -d "$images" ]] || { echo '缺少备份凭据文件或图片目录'; exit 1; }
[[ $(stat -c %a "$mysql_config") == 600 && $(stat -c %u "$mysql_config") == 0 ]] || { echo '备份凭据必须root所有且权限600'; exit 1; }
mkdir -p "$backup_root"
chmod 700 "$backup_root"
backup_dir=$(mktemp -d "$backup_root/$(date -u +%Y%m%dT%H%M%SZ)-XXXXXX")
was_running=false
if systemctl is-active --quiet campus-stationery; then was_running=true; fi
restart_if_needed() { if [[ "$was_running" == true ]]; then systemctl start campus-stationery; fi; }
trap restart_if_needed EXIT
# 停止应用写入，使数据库快照和图片归于同一暂停窗口；不要同时手工改库。
systemctl stop campus-stationery
mysqldump --defaults-extra-file="$mysql_config" --single-transaction --no-tablespaces --set-gtid-purged=OFF --default-character-set=utf8mb4 campus_stationery | gzip > "$backup_dir/database.sql.gz"
tar -czf "$backup_dir/products.tar.gz" -C /var/lib/campus-stationery products
(cd "$backup_dir" && sha256sum database.sql.gz products.tar.gz > SHA256SUMS)
printf '备份完成：%s\n' "$backup_dir"
# 不自动删除任何历史备份；失败目录需人工检查，未输出密码。
