# 自研 Java 博客

一个 Java 后端 + Vue 3 前端的个人博客项目。当前阶段已经具备项目基础、单管理员登录、文章发布流程、分类/标签和站点资料 API。

## 技术栈

后端：

* Java 17
* Spring Boot
* Spring Web
* Spring Security
* Spring Data JPA
* Flyway
* MySQL

前端：

* Vue 3
* Vite
* TypeScript
* Vue Router
* Pinia

## 目录结构

```text
backend/          Spring Boot 后端
frontend/         Vue 3 前端
docker-compose.yml  本地 MySQL
.trellis/         Trellis 任务和规范
```

## 本地启动

项目可以用两种方式本地启动：

* Docker MySQL 模式：更接近正式 MySQL 环境。
* 纯本机 local 模式：不依赖 Docker，后端使用 H2 文件数据库，适合 Docker Desktop 无法启动时继续开发。

### 方案 A：Docker MySQL 模式

#### 1. 启动 MySQL

```powershell
docker compose up -d mysql
```

MySQL 本地连接信息：

```text
Host: 127.0.0.1
Port: 3307
Database: my_blog
Username: blog_user
Password: blog_password
```

#### 2. 启动后端

```powershell
cd backend
mvn spring-boot:run
```

后端默认地址：

```text
http://localhost:8080
```

#### 3. 启动前端

```powershell
cd frontend
npm.cmd install
npm.cmd run dev
```

前端默认地址：

```text
http://localhost:5173
```

### 方案 B：纯本机 local 模式

当 Docker Desktop 无法启动时，可以直接用后端的 `local` profile。该模式使用 H2 文件数据库，数据文件位于项目根目录的 `data/` 下，已被 `.gitignore` 忽略。

#### 1. 启动后端

第一次使用该模式时，Maven 需要能下载 H2 依赖。

```powershell
cd backend
mvn -Plocal-h2 spring-boot:run
```

后端仍然运行在：

```text
http://localhost:8080
```

H2 控制台地址：

```text
http://localhost:8080/h2-console
```

H2 连接信息：

```text
JDBC URL: jdbc:h2:file:../data/my_blog_local
Username: sa
Password: 留空
```

#### 2. 启动前端

```powershell
cd frontend
npm.cmd install
npm.cmd run dev
```

前端默认地址：

```text
http://localhost:5173
```

该模式下的后端测试命令：

```powershell
cd backend
mvn -Plocal-h2 test
```

## 数据库初始化

后端使用 Flyway 管理数据库脚本。首次启动后端时会执行：

```text
backend/src/main/resources/db/migration/V1__init_schema.sql
```

应用启动时会自动保证存在一个默认管理员账号和默认站点资料。

默认管理员：

```text
Username: admin
Password: admin123
```

可以通过环境变量覆盖：

```text
BLOG_ADMIN_USERNAME
BLOG_ADMIN_PASSWORD
BLOG_ADMIN_DISPLAY_NAME
BLOG_SITE_NAME
BLOG_AUTHOR_DISPLAY_NAME
BLOG_SITE_URL
BLOG_SITE_DEFAULT_SHARE_IMAGE
BLOG_PRESENCE_OFFLINE_THRESHOLD_MINUTES
BLOG_PRESENCE_VIEWER_WINDOW_MINUTES
BLOG_PRESENCE_MAX_ACTIVITIES
BLOG_PRESENCE_REPORT_TOKEN
BLOG_ANALYTICS_READ_DEDUPE_WINDOW_MINUTES
BLOG_ANALYTICS_DUPLICATE_RETENTION_DAYS
BLOG_ANALYTICS_CLEANUP_CRON
BLOG_COMMENT_RATE_LIMIT_MINUTES
BLOG_COMMENT_MAX_SUBMISSIONS_PER_WINDOW
BLOG_COMMENT_MODERATION_ENABLED
BLOG_COMMENT_MODERATION_PROVIDER
BLOG_COMMENT_MODERATION_ENDPOINT
BLOG_COMMENT_MODERATION_API_KEY
BLOG_COMMENT_MODERATION_MODEL
BLOG_COMMENT_MODERATION_TIMEOUT_SECONDS
BLOG_CHAT_RATE_LIMIT_MINUTES
BLOG_CHAT_MAX_MESSAGES_PER_WINDOW
BLOG_CHAT_MAX_SSE_CONNECTIONS_PER_CONVERSATION
BLOG_CHAT_MAX_SSE_CONNECTIONS_PER_IP
BLOG_CHAT_MAX_PUBLIC_SSE_CONNECTIONS
BLOG_CHAT_MAX_ADMIN_SSE_CONNECTIONS
BLOG_UPLOAD_ROOT_DIR
BLOG_UPLOAD_PUBLIC_PATH
BLOG_UPLOAD_MAX_IMAGE_SIZE
BLOG_ACCESS_LOG_ENABLED
BLOG_ACCESS_LOG_SKIP_HEALTH
BLOG_TRUST_FORWARDED_HEADERS
BLOG_REQUEST_ID_HEADER
BLOG_LOG_MAX_USER_AGENT_LENGTH
```

## 线上日志与请求定位

后端会为每个普通请求生成或复用安全格式的 `X-Request-Id`，将其写入响应头和 MDC。访问日志按信号分级：5xx 为 ERROR，401/403/429 为 WARN，写请求为 INFO，普通成功读请求为 DEBUG；`/api/health` 默认不输出访问日志。

遇到线上问题时，优先让反馈者提供响应头中的 `X-Request-Id`。服务端日志只记录 method、脱敏 path、是否存在 query、status、耗时、客户端 IP、登录身份和截断后的 User-Agent，不记录 query 值、密码、Cookie、session、Authorization、请求体或响应体。登录/登出与上传拒绝/失败会额外输出独立的 `SECURITY_EVENT`。

`BLOG_TRUST_FORWARDED_HEADERS` 默认是 `false`。只有 Spring Boot 位于受控的 Nginx/Caddy 等反向代理之后，并且代理会覆盖外部传入的转发头时，才应设为 `true`；否则客户端可伪造来源 IP。前端只在浏览器控制台记录网络失败、5xx、429 和未捕获异常，并携带可用的 requestId，不会把日志回传服务端。

## 后端 API 状态

已实现前台读取 API：

```text
GET /api/posts
GET /api/posts/{slug}
GET /api/archive
GET /api/categories
GET /api/categories/{slug}/posts
GET /api/tags
GET /api/tags/{slug}/posts
GET /api/search
GET /api/site-profile
GET /api/posts/{slug}/comments
POST /api/posts/{slug}/comments
GET /api/series
GET /api/series/{slug}
POST /api/chat/conversations
GET /api/chat/conversations/{code}
POST /api/chat/conversations/{code}/messages
GET /api/chat/conversations/{code}/events
GET /api/presence
POST /api/presence
POST /api/presence/viewers
GET /rss.xml
GET /sitemap.xml
GET /robots.txt
GET /llms.txt
```

已实现后台管理 API：

```text
POST /api/auth/login
POST /api/auth/logout
GET /api/auth/me
GET /api/admin/posts
POST /api/admin/posts
GET /api/admin/posts/{id}
PUT /api/admin/posts/{id}
DELETE /api/admin/posts/{id}
POST /api/admin/posts/{id}/publish
POST /api/admin/posts/{id}/unpublish
GET /api/admin/categories
POST /api/admin/categories
PUT /api/admin/categories/{id}
DELETE /api/admin/categories/{id}
GET /api/admin/tags
POST /api/admin/tags
PUT /api/admin/tags/{id}
DELETE /api/admin/tags/{id}
GET /api/admin/site-profile
PUT /api/admin/site-profile
GET /api/admin/dashboard
GET /api/admin/series
POST /api/admin/series
GET /api/admin/series/{id}
PUT /api/admin/series/{id}
DELETE /api/admin/series/{id}
POST /api/admin/series/{id}/publish
POST /api/admin/series/{id}/unpublish
POST /api/admin/series/{id}/chapters
DELETE /api/admin/series/{id}/chapters/{postId}
PUT /api/admin/series/{id}/chapters/order
GET /api/admin/comments
GET /api/admin/comments/{id}
POST /api/admin/comments/{id}/approve
POST /api/admin/comments/{id}/hide
POST /api/admin/comments/{id}/reject
DELETE /api/admin/comments/{id}
```

后台 API 使用 session cookie 登录态。前台读取 API 不需要登录，后台 `/api/admin/**` 需要先登录。

## 本地检查

后端默认 MySQL 模式：

```powershell
cd backend
mvn test
```

后端纯本机 local 模式：

```powershell
cd backend
mvn -Plocal-h2 test
```

前端：

```powershell
cd frontend
npm.cmd run build
```

## RSS、站点地图和页面 SEO

后端会根据已发布文章与专栏生成公开检索入口，前端同时提供简洁的站点说明：

```text
GET /rss.xml
GET /sitemap.xml
GET /robots.txt
GET /llms.txt
```

`BLOG_SITE_URL` 必须配置为正式站点根地址，例如 `https://example.com`，RSS、sitemap、robots 和前端分享链接都会使用它生成绝对 URL。草稿、后台地址和后台 API 不会进入 RSS 或 sitemap。

`BLOG_SITE_DEFAULT_SHARE_IMAGE` 可配置默认分享图。文章详情页优先使用文章封面图生成 Open Graph/Twitter meta，没有封面时才回退到默认图或不输出图片 meta。

## 公开评论和审核

文章详情页支持公开评论和二级回复。访客提交时需要昵称、邮箱和正文；公开评论区只展示昵称、正文、创建时间和脱敏 IP，不公开邮箱、完整 IP、User-Agent 或审核原因。

评论默认进入模型审核流程：

```text
BLOG_COMMENT_MODERATION_ENABLED=false
BLOG_COMMENT_MODERATION_ENDPOINT=https://api.openai.com/v1/chat/completions
BLOG_COMMENT_MODERATION_API_KEY=
BLOG_COMMENT_MODERATION_MODEL=gpt-4o-mini
```

当模型审核未启用、未配置 API Key 或调用失败时，评论会进入待审状态，由后台评论管理人工 approve/hide/reject。`BLOG_COMMENT_RATE_LIMIT_MINUTES` 和 `BLOG_COMMENT_MAX_SUBMISSIONS_PER_WINDOW` 用于限制同一 IP 的提交频率。

## 后台访问统计

后台首页通过 `/api/admin/dashboard` 读取真实指标，包括文章数量、今日阅读、总阅读、7 天趋势、热门文章和最近操作日志。阅读事件只在公开文章详情接口命中已发布文章时记录，同一 IP 对同一文章会在 `BLOG_ANALYTICS_READ_DEDUPE_WINDOW_MINUTES` 窗口内去重。

## 作者在线状态采集

关于页支持展示作者在线状态、公开白名单活动和围观人数。后端接口为：

```text
GET /api/presence
POST /api/presence
POST /api/presence/viewers
```

作者状态上报需要请求头 `X-Presence-Token`。正式环境必须为后端和采集器配置相同的
`BLOG_PRESENCE_REPORT_TOKEN`；本地 `local` profile 默认使用
`local-presence-token`，避免额外配置。

推荐为当前 Windows 用户安装隐藏自启动：

```powershell
powershell -ExecutionPolicy Bypass -File tools/presence-collector/install-autostart.ps1
```

安装脚本会立即启动采集器，并写入当前用户的登录启动项。需要移除时执行：

```powershell
powershell -ExecutionPolicy Bypass -File tools/presence-collector/uninstall-autostart.ps1
```

也可以只在当前终端临时启动：

```powershell
powershell -ExecutionPolicy Bypass -File tools/presence-collector/presence-collector.ps1
```

采集脚本每 60 秒上报一次，会根据当前前台窗口映射 IDEA、Chrome、Microsoft Edge、Windows Terminal、PowerShell、CMD 等白名单 App，并尽量通过 Windows 系统媒体会话识别 QQ 音乐播放状态。Windows 锁屏或连续 5 分钟没有键鼠输入时会暂停上报；脚本不会上报窗口标题、项目路径、文件名或网页标题。

本地只验证采集 JSON 时可以执行：

```powershell
powershell -ExecutionPolicy Bypass -File tools/presence-collector/presence-collector.ps1 -Once -DryRun
```

## 导入 Markdown 文章

后台“写文章”页面支持导入单个 UTF-8 `.md` 或 `.markdown` 文件。导入只会填充当前新建文章草稿，不会自动保存、发布或创建分类标签；检查内容后仍需使用原有“保存草稿”或“发布文章”流程。

支持文件开头的 YAML Front Matter：

```markdown
---
title: 用 Markdown 导入一篇文章
slug: import-markdown-post
description: description、summary 或 excerpt 都可作为摘要
image: https://example.com/cover.png
category: Java 手记
tags:
  - Spring Boot
  - Vue
draft: true
---

# 用 Markdown 导入一篇文章

正文内容。
```

字段兼容规则：

* `summary`、`description`、`excerpt` → 摘要。
* `coverUrl`、`cover`、`image` → 封面图 URL。
* `category`、`categories` → 匹配已有分类的名称或 Slug，只使用第一个成功匹配的分类。
* `tags`、`tag` → 匹配已有标签的名称或 Slug。
* `status`、`draft`、`date`、`publishDate`、`publishedAt` 会被忽略，导入后始终保持草稿。

没有 Front Matter 时，导入器优先使用正文中的第一个一级标题作为标题，否则使用文件名。HTTP/HTTPS 图片地址会保留；本地相对图片不会自动上传，页面会列出需要手动处理的引用。第一版不支持 ZIP、图片目录、TOML/JSON Front Matter 和批量导入，单个文件上限为 2 MB。

## 当前状态

项目正在执行 Trellis 任务：

```text
.trellis/tasks/06-03-custom-java-blog
```
