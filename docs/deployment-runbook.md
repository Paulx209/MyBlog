# 生产部署与回滚手册

本手册适用于单机 `Nginx + Spring Boot + MySQL 8` 同域部署。Nginx 是唯一公网入口，Spring Boot 和 MySQL 只监听本机回环地址。

## 上线前准备

1. 复制 `.env.example` 为服务器上的受限环境文件，填入独立随机密码。不得将真实 `.env` 提交到 Git。`MYSQL_PASSWORD` 与 `SPRING_DATASOURCE_PASSWORD` 必须一致，但不得与 root 密码或管理员密码复用。
2. 将前端产物发布到新的带版本目录，例如 `/var/www/my-blog/releases/20260813-120000`，暂不切换 `current` 软链接。
3. 保留当前 JAR、前端产物和 `/etc/nginx/conf.d/my-blog.conf` 的完整副本，记录版本号与 SHA-256。
4. 将 [Nginx 配置](../deploy/nginx/my-blog.conf) 中的 `blog.example.com`、证书路径和静态目录替换为实际值。后端必须配置 `SERVER_ADDRESS=127.0.0.1`、`BLOG_TRUST_FORWARDED_HEADERS=true` 和 `BLOG_SESSION_COOKIE_SECURE=true`。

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

本次迁移只允许新增字段、数据回填与索引，常规回滚不还原数据库。只有数据库本身已损坏且已明确接受丢失上线后新写入数据时，才由 DBA 人工恢复上线前备份；不提供自动降级或删库脚本。
