# 生产部署与回滚手册

本手册适用于单机 `Nginx + Spring Boot + MySQL 8` 同域部署。Nginx 是唯一公网入口，Spring Boot 和 MySQL 只监听本机回环地址。

## 域名准备期间的 IP 预览

使用 [`my-blog-ip-preview.conf`](../deploy/nginx/my-blog-ip-preview.conf) 提供临时 HTTP 页面访问。它关闭公网 `/admin`、`/api/admin`、`/api/auth` 和聊天入口；后端仍启用 `prod` 和 Secure Cookie。域名与 HTTPS 配置完成后切换到正式 Nginx 配置，再开放后台。

部署文件：[`my-blog.service`](../deploy/systemd/my-blog.service)、[MySQL 内存配置](../deploy/mysql/my-blog.cnf)、[首次文章导入脚本](../deploy/import-initial-content.py)。配置目录必须允许服务用户遍历：MySQL 的 `/etc/mysql` 及其配置子目录使用 755，普通 `.cnf` 使用 644；博客密钥目录 `/etc/my-blog` 使用 700、环境文件使用 600，由 systemd 读取。

发布布局：

```text
/opt/my-blog/releases/<release>/app.jar
/opt/my-blog/current -> releases/<release>
/var/www/my-blog/releases/<release>/
/var/www/my-blog/current -> releases/<release>
/etc/my-blog/my-blog.env
/var/lib/my-blog/
/srv/backups/my-blog/
```

在本地完成前后端检查及构建后上传带哈希清单的发布包。首次导入必须先备份新建生产库，再在服务器回环地址调用管理员 API；导入脚本拒绝含未知文章的目标库，逐张上传并校验 BOS 图片，所需文章及站点资料核对成功后仅删除已知 V13 示例文章。日常备份使用 [`my-blog-backup.sh`](../deploy/my-blog-backup.sh) 及配套 systemd timer。

## 全新生产库的迁移基线

历史 V13 在一条 UPDATE 中多次读取同一临时表，会触发 MySQL 8 的 `Can't reopen table`。V1–V14 保持原始校验值；`prod` 同时加载 `db/migration` 与 `db/baseline`，全新库自动执行 `B14__initial_schema.sql` 快照，再执行未来的新迁移。快照中使用普通中间表，并在完成后删除，最终结构及示例文章与 V14 状态一致。

已有 Flyway 历史的数据库会忽略 B14，继续按 V 迁移升级。因此该快照只解决首次建库；已有 MySQL 库若尚未经过 V13，仍需在克隆库制定专项升级方案，不能自动 repair 或将版本号直接改为 14。初次发布没有已上线旧版本可供回退，应以验证后的首个发布包和备份建立回滚基线。

## 上线前准备

1. 复制 `.env.example` 为服务器上的受限环境文件，填入独立随机密码。`BLOG_ADMIN_PASSWORD` 至少 8 个字符，`SPRING_DATASOURCE_PASSWORD` 至少 16 个字符。不得将真实 `.env` 提交到 Git。`MYSQL_PASSWORD` 与 `SPRING_DATASOURCE_PASSWORD` 必须一致，但不得与 root 密码或管理员密码复用。
2. 将前端产物发布到新的带版本目录，例如 `/var/www/my-blog/releases/20260813-120000`，暂不切换 `current` 软链接。
3. 保留当前 JAR、前端产物和 `/etc/nginx/conf.d/my-blog.conf` 的完整副本，记录版本号与 SHA-256。
4. 将 [Nginx 配置](../deploy/nginx/my-blog.conf) 中的 `blog.example.com`、证书路径和静态目录替换为实际值。后端必须配置 `SERVER_ADDRESS=127.0.0.1`、`BLOG_TRUST_FORWARDED_HEADERS=true` 和 `BLOG_SESSION_COOKIE_SECURE=true`。

## 百度 BOS：公共读、STS 鉴权上传

本地默认使用磁盘存储。BCC 生产环境使用实例角色提供的 STS 临时凭证，不配置长期 AK/SK，不向浏览器下发凭证。前端仍通过管理员上传接口提交图片，该接口继续要求 session、管理员权限和 CSRF token。

1. 百度智能云控制台 → 多用户访问控制 → 策略管理，创建自定义策略，内容参考 [`instance-role-policy.json`](../deploy/bos/instance-role-policy.json)。范围限定北京地域 `etge209/blog-images/*`，允许上传；不关联 `BosFullAccess`。
2. 角色管理 → 创建角色，载体选择“云产品”，载体实体选择“云服务器 BCC”，关联上一步策略。建议名称 `my-blog-bos-uploader`。
3. BCC 实例列表 → 目标实例 → 更多 → 实例设置 → 设置 IAM 角色，核对现有角色；若尚未绑定，绑定上一步角色。每台实例只能绑定一个角色，有既有业务角色时应先检查其用途。
4. BOS → `etge209` → 权限配置，为所有用户增加 **GetObject** 权限，范围为 `etge209/blog-images/*`。参考 [`public-read-policy.json`](../deploy/bos/public-read-policy.json)，将规则合并到现有 ACL，保留桶所有者及其他必要规则。不要授予匿名用户写入、删除或列举权限。应用不会主动更改 ACL。
5. 在后端服务的环境文件中配置以下变量，随后重启服务：

```dotenv
BLOG_UPLOAD_PROVIDER=bos
BLOG_BOS_ENDPOINT=https://bj.bcebos.com
BLOG_BOS_BUCKET=etge209
BLOG_BOS_PUBLIC_BASE_URL=https://etge209.bj.bcebos.com
BLOG_BOS_KEY_PREFIX=blog-images
BLOG_FEISHU_ENABLED=false
```

SDK 使用地域 Endpoint 上传；数据库保存 `https://etge209.bj.bcebos.com/blog-images/<yyyy>/<MM>/<UUID>.<ext>` 这样的永久对象地址，不保存会过期的签名 URL。切换存储不会自动迁移已有 `/uploads/` 图片，也不会改写已有文章；发布前需要将目标文章配图重新上传并替换引用。

后端仅从固定的 `http://169.254.169.254/latest/meta-data/sts-credential` 读取凭证，禁止代理和重定向，连接与读取超时均为 2 秒，响应上限 16KB。凭证按最多 4 分钟缓存，并在过期前 30 秒刷新；刷新失败时返回 503，不继续使用过期凭证，不退回磁盘存储。BOS 请求使用完整、不可变的 AK/SK/token 快照，连接超时 3 秒，读取超时 15 秒。

`/api/health` 在 BOS 模式下只检查有效临时凭证，**不证明桶授权、网络写入或匿名读取成功**。上线验收必须通过后台上传一张真实图片，检查返回对象地址匿名访问为图片、文件哈希一致，并验证匿名上传被拒绝。BOS 直接响应不会经过应用的本地资源拦截器，应单独检查云端响应头。上传校验（大小、扩展名、Content-Type、魔数）与本地模式共用。

2026-12-10 初次检查时，STS 元数据接口返回空响应。用户随后绑定角色并开放公共读；20:44 的云端 HTTP 实测已通过 STS 上传、匿名读取及字节校验，匿名上传返回 403。博客 Java 上传接口的部署后完整流程仍需验收。不要将完整元数据响应或凭证复制到聊天、日志或仓库。

未完成下载地址及资源边界校验的飞书服务端导入接口默认关闭（`BLOG_FEISHU_ENABLED=false`）。现有文章、本地 Markdown 导入和已完成的 CLI 导入不受影响；完成下载安全约束前，生产环境保持关闭。

官方参考：[BCC 设置 IAM 角色](https://cloud.baidu.com/doc/BCC/s/jm4bbrdmn)、[BOS STS 访问控制](https://cloud.baidu.com/doc/BOS/s/Tjwvysda9/)、[BOS IAM 策略](https://cloud.baidu.com/doc/BOS/s/5k1rlj1lk)。

## 备份与迁移

先停止旧后端写入，再做一致性备份。下面的文件名只是示例，备份应写入加密且有容量监控的目录：

```bash
mysqldump --single-transaction --routines --triggers --set-gtid-purged=OFF \
  -h 127.0.0.1 -P 3307 -u root -p my_blog \
  > /srv/backups/my_blog-before-20260813.sql
sha256sum /srv/backups/my_blog-before-20260813.sql \
  > /srv/backups/my_blog-before-20260813.sql.sha256
```

启动新 JAR，让 Flyway 自动执行 `migrate`，不设置 `baselineOnMigrate`，不自动调用 `repair`。等待 `GET http://127.0.0.1:8080/api/health` 返回 200，并检查 `flyway_schema_history`、新增字段和索引。

MySQL DDL 非事务化。如迁移中断，保持维护状态，对照对应的 `V*.sql` 逐项查看 `information_schema.columns` 和 `information_schema.statistics`。只有在备份已验证、实际结构已达到该脚本最终状态时，才可由 DBA 手工补齐缺失步骤并执行受控 `flyway repair`。

## 切流与冒烟

```bash
nginx -t
curl --fail http://127.0.0.1:8080/api/health
```

`nginx -t` 通过后再原子切换前端 `current` 软链接和 Nginx 配置，然后 reload。从外网检查：

- `/api/health` 为 200，首页和 `/posts/<slug>` 直接刷新均成功。
- 后台登录可用，`JSESSIONID` 含 `Secure`/`HttpOnly`/`SameSite=Lax`，`XSRF-TOKEN` 含 `Secure`/`SameSite=Lax` 且不含 `HttpOnly`。
- 上传真实 JPEG/PNG/GIF/WebP 后可访问，响应含 `X-Content-Type-Options: nosniff`；伪装图片被 400 拒绝。
- 后端日志中的客户端 IP 为真实地址，外部伪造 `X-Forwarded-For` 不能覆盖 Nginx 写入的 `$remote_addr`。
- 用受控脚本验证登录与心跳限流返回 429，不对生产账号执行大规模尝试。

## 回滚演练

发布前，在迁移后的 MySQL 克隆库上启动上一版 JAR，且仅对该回滚演练设置：

```bash
SPRING_FLYWAY_IGNORE_MIGRATION_PATTERNS='*:future' java -jar my-blog-previous.jar
```

上一版必须能通过健康检查和读取冒烟，否则禁止上线。

## 生产回滚

上一版应用不会维护 V11 新增的 `posts.read_count` 聚合字段。为避免回退期间产生无法自动补记的阅读计数，回退必须保持维护模式，不得让上一版接受文章读取或其他业务写入；不能把“旧 JAR 能启动”误当成数据写入完全向后兼容。

1. 停止新版写入并保持 Nginx 维护页，保留故障日志与当时数据库快照。
2. 换回已演练的上一版 JAR，并设置 `SPRING_FLYWAY_IGNORE_MIGRATION_PATTERNS=*:future`，只在维护网络内完成健康检查。
3. 原子切回上一版前端目录和 Nginx 配置，执行 `nginx -t` 后 reload。
4. 确认无需继续使用新版聚合统计后再解除维护状态；若必须保留回退窗口内的业务写入，应先制定并验证专门的数据对账方案。

V12/V14 会删除旧标签表，并非仅追加字段和索引。发布前必须在隔离 MySQL 8 克隆库验证迁移及指定旧版本的兼容性；依赖这些表的旧版本不能只替换 JAR 回滚。若需恢复数据库，保持维护状态，核对备份并明确处理上线后的新增数据，再人工执行恢复；不提供自动降级或删库脚本。

## About 名片的最近活动

名片展开时每 5 秒读取同源的 `/desk-status.json`。本地 Vite 代理默认使用独立状态页预览服务的 `127.0.0.1:5268/status.json`。

未启动 5268 服务时，可在 `frontend/.env.development.local` 中设置 `BLOG_PREVIEW_ACTIVITY_ORIGIN=https://sonicge.top`。Vite 开发服务器会只读获取该站的 `/desk-status.json` 和 `/api/presence`。此时预览中的名片访客心跳也只读取公开状态，不上报访客标识。移除该配置即可恢复本地数据源。

生产发布时在新的静态站点根目录执行以下命令，复用 8091 已公开的单个 JSON 文件。不要公开整个状态目录。

```sh
ln -s /var/lib/etge-now-feed/state/status.json desk-status.json
```

确认新版本的 HTTPS 路径返回 JSON，且 `checkedAt` 和 `activities` 与同一时段的 8091 数据一致。缺少状态服务时名片仍可使用，详情显示暂时不可用。切换前保留线上入口的备案、加载占位及代码复制片段。
