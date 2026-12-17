# 部署状态（2026-12-10）

## 2026-12-13 首页文章封面

前端版本 `20261213T075637Z-covers` 已上线，上一版为 `20261213T073439Z-reading`。首页和文章分享元数据优先使用 `posts.cover_url`；直接写库时留空或设为 NULL，前端按 `(id % 50) + 1` 从 BOS 的 `blog-images/blog-covers/v1/001.webp` 至 `050.webp` 选取封面。固定编号，避免更换旧文章的配图。原图来源和校验值保存在 `artifacts/cover-library-v1/sources.json`，图库备份为同目录的 `covers.tar`。

39 项前端测试和生产构建通过。公网校验了 54 个前端文件、50 张 WebP 图片和健康接口。桌面和移动端实测 5 篇文章封面各异，刷新后对应关系稳定。

## 2026-12-13 阅读页更新

前端已切换至 `20261213T073439Z-reading`，上一版 `20261210T134922Z-dark-reading` 保留在服务器发布目录。新版采用统一明暗背景、宽屏左侧目录、窄屏折叠目录、阅读进度和文内搜索。前端 36 项测试及生产构建通过。公网 54 个构建文件均与发布清单匹配，健康接口返回 200。Chrome 检查了 5 篇文章的桌面和手机明暗主题，并在《对于最终一致性的思考》验证目录、搜索、图片缩放和回到顶部。发布清单与截图见 `artifacts/frontend-20261213T073439Z-reading/`。

## 2026-12-10 首次部署

应用已部署至 BCC `120.48.95.54`。公网 `http://120.48.95.54/` 可访问；首页、关于页、文章页、健康接口均为 200。当前共发布 5 篇文章，配图和首页背景共 4 张存储于 BOS，正文和文件内容核对通过。域名与备案尚在准备；当前为临时 HTTP 预览，公网后台保持关闭。

后端发布版本仍为 `20261210T130348Z`，JAR SHA-256：`06fc79251e4a352e57de6ff8a020ae6fdd7c1713b521a3b2179676ff58f6fe4c`。前端已更新至 `20261210T134922Z-dark-reading`，包含顶栏头像/作者名称修正及深色模式阅读面修复；本地当前分支 `fix/article-dark-reading`，保留已有未提交修改，未提交或推送。服务器文件及公网前端哈希均已核对。

## 已完成与证据

| 项目 | 结果 |
| --- | --- |
| 前端 | 36 项测试、TypeScript 检查和生产构建通过 |
| 后端 | 不启用 local-h2 的 `mvn clean verify`：76 项通过；生产 JAR 不含 H2 或腾讯 COS |
| 运行环境 | Java 17、MySQL 8.0.46、Nginx 1.24，原生服务部署；应用以专用 my-blog 用户运行 |
| MySQL 初次迁移 | 隔离库通过 B14 基线、JPA validate、健康检查及示例文章读取；V1–V14 原始 SHA-256 保持一致 |
| 生产数据 | 保留原有“最终一致性”，新增实时一致性、Spring Boot 并发、CDC 推拉模式、MySQL/Redis 一致性，共 5 篇已发布文章；新增前后均验证原有文章指纹一致 |
| 图片迁移 | 原有 2 张资源及本次 2 张文档配图均通过 Java 管理员上传接口保存到 BOS，匿名读取的内容哈希与文件一致，数据库保存永久对象地址 |
| 内容核对 | 新增 4 篇经结构和面向读者的文字整理，目录分别为 15、10、9、19 项；代码示例、主要论点及图示保留，私人评论不发布；原文和版本 SHA-256 已备份 |
| 上传与登录安全 | 有效会话上传成功；伪装图片为 400、缺少 CSRF 为 403；实际 Cookie 的 Secure、HttpOnly、SameSite 属性符合预期 |
| BOS 权限 | STS 上传 200、匿名读图 200、匿名上传 403 |
| 服务与端口 | systemd 开机启动；MySQL 仅 127.0.0.1:3306，后端仅回环 8080；Nginx 监听 80，公网管理与认证路径为 403 |
| 备份恢复 | 首次发布的备份已恢复到独立库，文章、上传记录和 Flyway 版本核对通过，测试库/账号已清理；本次新增 4 篇前后再次备份，新增后备份为 my-blog-20261210T135221Z.sql.gz |
| 重启持久化 | 后端重启后健康检查正常，文章和图片记录保留；无自动重启循环 |
| 定期备份 | my-blog-backup.timer 已启用，每日约 04:20 执行，备份位于 /srv/backups/my-blog |
| 浏览器验收 | 经 SSH 隧道验证部署实例；最新 5 篇文章 × 桌面/手机 × 明暗主题共 20 组通过，正文/标题/表格/代码等采样对比度最低约 5.22:1，目录目标均有效，无运行时异常和横向溢出；顶栏头像与关于页一致，姓名为 etge |
| 公网 HTTP 验收 | 已发布共 5 篇；新增文章正文与审定版逐字匹配（仅图片地址迁移），配图哈希一致。公网前端文件与最新发布清单一致，管理/认证路径仍为 403 |

日志：`artifacts/deploy-frontend-test.log`、`artifacts/deploy-frontend-build.log`、`artifacts/deploy-baseline-clean-verify.log`。发布包及文件清单：`artifacts/release-20261210T130348Z/`。截图及浏览器检查：`artifacts/deployed-preview/`。以上为未纳入 Git 的本机产物。

本次资料：`artifacts/feishu-import-20261210/` 保存 4 篇原文、整理版、源图、编辑清单与公网核对结果；`artifacts/dark-mode-check/deployed.json` 保存 20 组阅读面检查；`artifacts/header-avatar-check/deployed.json` 保存顶栏头像检查。前端最新检查日志为 `artifacts/dark-reading-test.log` 和 `artifacts/dark-reading-build.log`。

服务器检查记录保存在 `/root/my-blog-deploy/`，包括 MySQL 基线、导入、备份恢复和实际会话安全检查。凭据保存在 `/etc/my-blog/my-blog.env`，权限 600，不输出到日志或文档。

## 当前待完成

1. **正式域名与 HTTPS**：用户正在购买域名及准备备案。完成后调整 BLOG_SITE_URL、申请证书、切换正式 Nginx 配置，再开放公网后台；Secure Cookie 保持启用。
2. **首个发布回滚基线**：这是首次部署，没有已上线旧版本可供回退。已保留当前已验证产物与数据库备份；早期被 MySQL 检查拒绝的候选包已标记 DO_NOT_DEPLOY，不可作为回滚版本。

公网复验的浏览器边界：当前自动化 Chrome 将公网 HTTP 请求改为 HTTPS 后返回 `net::ERR_BLOCKED_BY_CLIENT`，因此未将这次公网浏览器渲染复验计为通过。桌面/移动端页面检查使用同一部署实例的 SSH 隧道完成，公网 HTTP 则由独立请求及服务器日志验证；两者的验证范围分别记录。详情见 `artifacts/deployed-preview/http-check.json`、`public-content-check.json`、`home-public-check.log`。

## 首次迁移修复与边界

隔离 MySQL 首次运行历史 V13 时复现错误 1137：一条 UPDATE 多次引用同一临时表。新增 `db/baseline/B14__initial_schema.sql`，仅在 prod 中额外加载，供空库建立 V14 状态；快照使用普通中间表并在完成后删除。历史迁移未改写，已有 Flyway 历史的库会忽略该快照。已有 MySQL 库若尚需经过 V13，仍须单独验证升级方案；本次不宣称解决该旧库升级路径。

飞书服务端外部下载导入保持关闭。Trellis 已停用，继续遵守[开发规范摘要](project-conventions.md)。操作路径与后续 HTTPS 切换见[部署手册](deployment-runbook.md)。

## 2026-12-11 数据日期与作者状态补充

5 篇文章的 `published_at` 已按飞书 `obj_create_time` 转为北京时间设置：最终一致性 8 月 9 日、实时一致性 8 月 18 日、Spring Boot 并发 8 月 20 日、CDC 推拉模式 8 月 23 日、MySQL/Redis 一致性 11 月 26 日，年份均为 2026。实时一致性文档标题中的“9.1”与创建日期不同，以元数据为准。更新前完成数据库备份，更新后核对正文等字段指纹及公网返回时间；入库时间 `created_at` 保留。原始元数据、日期映射和前后快照在本机 `artifacts/article-dates-20261211/`，服务器审计资料在 `/root/my-blog-deploy/article-dates-20261211/`。

作者状态断点是本机旧采集器仍上报 localhost。已在作者当前 Windows 用户下配置后台采集和登录启动，经专用 SSH 账号的加密隧道上报云端；令牌以当前用户 DPAPI 加密保存在本机，密钥目录仅允许当前用户访问。云端后端无需重启，公网接口已收到实际前台应用心跳。实际中断专用隧道后重连成功，重新安装启动项后无重复采集器；专用账号只允许转发回环 8080，数据库转发、远程转发和 shell 会话实测被拒绝，无令牌上报返回 401。Windows 注销/重启后的自动运行仅完成配置，未为验证而中断用户会话；锁屏及空闲离线逻辑沿用原实现，本次未模拟改变用户活动。

脚本与配置说明见 [作者状态采集](../tools/presence-collector/README.md)。本次未修改前后端业务代码，验证范围为 PowerShell 语法、真实采集上报、断线重连、后台重启、SSH 权限和数据库日期核对；未重复运行无关的应用测试。
