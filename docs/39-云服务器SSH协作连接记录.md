# 云服务器 SSH 协作连接记录

日期：2026-10-11。

用户明确授权助手直接连接其云服务器执行部署命令，登录用户 ubuntu。用户随后澄清目前只有密码登录，不在聊天中提供密码。

## 实际检查

首次使用本机已有密钥及 StrictHostKeyChecking=yes、BatchMode=yes 进行连接，返回 Permission denied (publickey,password)。未登录成功，也未执行远端命令。

随后生成项目专用 Ed25519 密钥，保存在 Git 忽略的 .local/ssh-cloud 目录，私钥关闭继承并授予当前 Windows 用户访问权限。仅向用户展示公钥，未打印、提交或上传私钥。已检查 git check-ignore 确认该私钥路径被忽略。

## 待用户添加公钥

用户在已登录的 ubuntu 服务器终端创建 ~/.ssh，权限 700，将本次聊天提供的公钥追加到 ~/.ssh/authorized_keys，权限 600。不覆盖已有 authorized_keys，不关闭密码登录，不更改 SSH 服务配置。Linux 公钥追加方式为 printf '%s\n' '实际公钥' >> ~/.ssh/authorized_keys。

用户确认公钥已添加后，助手通过专用密钥、IdentitiesOnly=yes、BatchMode=yes 和 StrictHostKeyChecking=yes 实际登录成功，whoami 返回 ubuntu；sudo -n true 成功。未读取或上传私钥、未接收服务器密码。
