# 生产上线安全加固设计

日期：2026-08-13

## 目标与边界

项目以“单机 Nginx 同域 + Spring Boot + MySQL 8”方式上线。本次修复公网暴露后可被直接利用的安全缺口与会导致生产失败的数据风险，不引入 Redis、分布式网关、分页重构或 UI 改版。

现有未提交的 CSRF、Cookie 与前端会话失效处理属于用户改动，实施时必须保留并回归验证。

## 架构

Nginx 终止 HTTPS、托管 Vue 静态文件，并将 `/api` 与 `/uploads` 代理到只监听 `127.0.0.1` 的 Spring Boot。代理固定设置 `X-Forwarded-For $remote_addr`、`X-Real-IP $remote_addr`、`X-Forwarded-Proto $scheme` 和 `Host $host`，不拼接公网请求携带的转发链。后端使用 `server.forward-headers-strategy=none`，只由 `ClientRequestInfo` 在 `BLOG_TRUST_FORWARDED_HEADERS=true` 时读取 Nginx 重写后的地址。Vue 使用 history 路由，只有普通前端路径回退到 `index.html`；`/api/` 与 `/uploads/` 始终代理后端，缺失上传返回后端 404，不进入 SPA fallback。

Spring Boot 新增生产 profile：启用 Secure Cookie，要求 `SPRING_DATASOURCE_USERNAME`、`SPRING_DATASOURCE_PASSWORD`、`BLOG_ADMIN_USERNAME` 和 `BLOG_ADMIN_PASSWORD` 由环境变量提供。用户名必须非空；数据库密码和管理员密码至少 16 个字符，并拒绝空白、与用户名相同、`admin123`、`blog_password`、`root_password`、`password`、`changeme` 等不区分大小写的已知弱值。校验错误只报告变量名称，不输出秘密。`AdminUserInitializer` 继续以生产环境变量为权威来源：已有管理员在每次启动时校验密码哈希并轮换为配置值；Nginx 只有在 readiness 成功后才切流，因此弱的持久化哈希不会在新版本就绪前继续对外服务。

生产 Cookie 契约分别为：`JSESSIONID` 使用 `Secure=true`、`HttpOnly=true`、`SameSite=Lax`、`Path=/`、不设置 Domain；`XSRF-TOKEN` 使用 `Secure=true`、`HttpOnly=false`、`SameSite=Lax`、`Path=/`、不设置 Domain，前端通过 `X-XSRF-TOKEN` 请求头回传。测试分别断言两类 Cookie，不能把 CSRF Cookie 错设为 HttpOnly。

## 应用安全控制

登录使用基于 `Clock` 的 JVM 固定窗口计数器，适配当前单实例部署。账号先执行 trim、Unicode 小写和 64 字符截断，再以 SHA-256 摘要进入 key，内存中不保存攻击者提交的原始账号。15 分钟内，同一“IP + 账号”前 5 次失败仍返回 401，第 6 次请求起返回 `429 RATE_LIMITED`；同一 IP 前 30 次总失败后，第 31 次请求起返回 429。成功登录只清除对应账号组合的状态，不清除该 IP 对其他账号的失败计数。

计数器最多保存 10,000 个 key，每 256 次操作清理已过期窗口；达到上限时先清理，仍满则对新 key 失败关闭并返回 429，不再分配内存。窗口边界为 `[windowStart, windowStart + duration)`，到期时原子替换。测试注入可控 `Clock` 覆盖阈值、边界、成功清理、容量上限和过期回收。服务重启会清空状态；将来水平扩容时需迁移到 Redis 或共享网关。

公开访客心跳复用同一有界固定窗口计数器，在进入数据库前按真实客户端 IP 限制为每分钟 30 次，第 31 次起返回 429。Nginx 对登录和心跳统一采用每 IP 每分钟 120 次、`burst=60 nodelay` 的粗粒度保护，`limit_req_status 429` 并通过命名错误位置返回与应用兼容的 JSON `RATE_LIMITED`；该阈值高于应用阈值，正常的应用限流测试不会被 Nginx 抢先拦截。

删除分类前统计所有状态的引用文章。存在引用时返回 `409 CONFLICT`，不自动解除文章关联、不级联删除内容。数据库外键仍是最终并发不变量；删除后立即 flush，并将并发创建/改绑文章导致的 `DataIntegrityViolationException` 翻译为同一个 409，消除“先检查后删除”的竞态。

公开上传只允许现有业务支持的 JPEG、PNG、GIF 和 WebP；服务端同时校验扩展名、声明的 `Content-Type` 与文件魔数，拒绝 SVG、HTML 和不匹配内容。文件名由服务端 UUID 生成，规范化后的目标路径必须位于上传根目录内。`/uploads/` 仅提供公开读取，响应带正确图片 `Content-Type` 与 `X-Content-Type-Options: nosniff`；上传写接口继续要求管理员鉴权。Nginx 不直接解释上传内容，也不对缺失文件应用 SPA fallback。

## 阅读统计与数据保留

新增 Flyway 迁移，为 `posts` 增加非空 `read_count BIGINT DEFAULT 0`，并按现有 `post_read_events.counted=true` 数据回填；为事件表增加可空 `dedupe_bucket BIGINT`，历史行允许为 NULL，新写入必须设置。固定去重桶按服务器配置时区把事件时间换算为 epoch minute，再除以配置的去重分钟数；数据库唯一索引 `(post_id, ip_address, dedupe_bucket)` 是并发不变量。新阅读使用 `INSERT IGNORE` 原子争抢唯一键，只有实际插入 1 行时才原子执行 `posts.read_count = read_count + 1`，两步位于同一事务，避免并发“先查后写”双计数。

累计阅读量和热门文章读取 `posts.read_count`；今日阅读与 7 日趋势继续读取事件表。事件默认按应用配置的 `Asia/Shanghai` 时区保留 90 天，删除条件严格为 `created_at < cutoff`，等于 cutoff 的记录保留。新增 `created_at` 支持索引；清理由独立事务每批删除 1,000 行、单次调度最多 20 批。批次失败记录一次带 requestId/任务标识的服务端错误，已提交批次不回滚，剩余数据在下一次每日调度重试，不影响阅读写入。

## Flyway 与 CI

现有 H2 测试保留用于快速单元/集成验证。GitHub Actions 后端任务增加 MySQL 8 service，以生产 profile 所需的安全测试凭据启动完整 Spring 上下文，让 Flyway 按真实 MySQL 方言运行全部迁移。任何迁移或 Hibernate schema validation 失败都使 CI 和生产启动失败。

MySQL DDL 非事务化，因此迁移按“新增带默认值字段 → 回填累计值 → 新增可空桶字段 → 创建索引”的可检查阶段执行。上线时先停止旧后端写流量并备份数据库，再由新版本执行迁移，避免回填期间漏记。自动启动绝不执行 Flyway repair；若阶段中断，运维按 runbook 检查 `information_schema`、字段值和索引，只在备份可用且实际结构达到该阶段预期后手工完成缺失步骤并执行受控 repair，然后重新跑 migrate/validate。

## 部署配置

仓库提供可执行的 Nginx 示例配置与生产环境变量说明。配置包含 HTTPS、安全响应头、5MB 上传限制、静态缓存、SPA fallback、`/api` 与 `/uploads` 代理、可信转发头覆盖、登录与访客心跳限速。后端端口只监听 `127.0.0.1`。测试同时证明未开启信任时伪造的 `X-Forwarded-*` 被忽略，并静态断言 Nginx 对公网头使用覆盖赋值而非 `$proxy_add_x_forwarded_for`。

`docker-compose.yml` 中的数据库密码改为必填环境变量，不再提供弱默认值；`.env.example` 只提供占位说明，不提供可复制上线的弱密码。

## 错误处理

* 弱或缺失生产凭据：应用启动失败，错误指出待配置项。
* 登录达到阈值：HTTP 429，稳定错误码 `RATE_LIMITED`，不泄露账号是否存在。
* 心跳达到阈值：HTTP 429，且不执行数据库查询或写入。
* 分类仍被引用：HTTP 409，返回可读中文提示。
* Flyway 失败：拒绝启动，不跳过、不 repair、不自动降级。

## 测试与验收

自动测试覆盖生产凭据完整拒绝策略和已有管理员轮换、登录阈值/窗口/容量/成功清理、心跳写前限流、分类预检查及外键竞态翻译、上传魔数与 `nosniff`、历史阅读回填、唯一桶并发、原子递增、精确清理边界与批次上限。原有 CSRF/Session、后端测试、前端测试、类型检查和生产构建必须全部通过。

上线后检查 `/api/health`、首页、文章深层链接刷新、后台登录和图片访问；确认 Cookie 的 Secure/HttpOnly/SameSite 属性，确认后端日志记录真实客户端 IP，并对登录和心跳执行受控限流测试。

## 上线与回滚

上线前备份 MySQL，并保留上一版 JAR、前端产物和 Nginx 配置。先运行 Nginx 语法检查，再原子切换配置。发布候选必须在迁移后的 MySQL 克隆库上实际启动上一版 JAR，并通过 `SPRING_FLYWAY_IGNORE_MIGRATION_PATTERNS=*:future` 完成健康检查，证明回退工件兼容；未通过则禁止上线。生产回退时使用经过演练的上一版工件和该配置。若数据库本身损坏，只恢复上线前备份，不执行自动破坏性降级脚本。

## 验收条件

* 生产环境无法使用缺失或已知弱凭据启动。
* 登录暴力尝试和匿名心跳写放大均被可测试地限制。
* 删除被引用分类不再返回 500。
* 阅读事件可过期清理，累计统计保持单调不减。
* Nginx 同域部署支持 API、上传资源与所有 Vue 深层路由。
* MySQL Flyway、后端、前端全部验证通过。
