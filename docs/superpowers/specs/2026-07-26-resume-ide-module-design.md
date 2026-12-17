# 简历展示模块设计：VS Code 风格 IDE

日期：2026-07-26
状态：已与作者逐节确认

## 背景与目标

博客需要一个个人简历展示模块，不采用传统 PDF 内嵌展示。经过多方案对比（滚动叙事时间线 / 终端·IDE 模拟器 / 能力仪表盘），确定方向为 **VS Code 风格 IDE**：简历伪装成一个开发环境，左侧文件树是简历目录，点开文件在"编辑器"中渲染为可读的排版内容。

已确认的核心约束：

* **受众是招聘方 / HR**：信息获取效率是底线，创意是加分项。
* **作者是前端开发**：页面本身就是作品，实现质量即能力证明。
* **数据放前端配置文件**：无后端工作量，改内容重新构建即可。
* **提供 PDF 下载入口**：静态文件，满足招聘流程中转发文件的需要。

## 整体形态

* 简历是博客的普通公开页面：路由 `/resume`，挂在 `PublicLayout` 下（与 `about`、`projects` 平级），懒加载。公共导航新增「简历」入口。
* IDE 以**悬浮窗口**形式呈现在博客页面内：保留顶部导航与站点氛围背景，窗口带 macOS 风格标题栏（红黄绿灯）、投影。不做全屏接管。
* 窗口标题栏右侧有显眼的「⇄ 标准视图」切换按钮；底部状态栏放 `⎇ main`、联系方式、「⬇ 下载 PDF」。
* 支持 `?view=standard` 直链：发给 HR 的链接可直接进入传统视图。

## 数据模型：单一数据源，两种渲染

简历内容只维护一处：`src/config/resume.ts` 导出类型化的 `ResumeData` 对象。

```
ResumeData {
  profile        // 姓名、头衔、一句话简介
  skills         // 按分组（框架/语言/工程化等），可选熟练度
  experiences[]  // 公司、职位、起止时间、要点列表、技术栈
  projects[]     // 名称、描述、亮点、链接（演示/仓库）、技术栈
  education[]    // 可选
  contact        // 邮箱、GitHub 等
  pdfUrl         // public/ 下静态 PDF 路径
}
```

IDE 视图的**虚拟文件树由数据推导生成**（不手写目录）：

| 虚拟文件 | 数据来源 | 渲染方式 |
|---|---|---|
| `关于我.md` | profile | markdown-it 渲染为排版内容 |
| `技能.json` | skills | 语法高亮的真 JSON（短小可扫读） |
| `工作经历/<年份-公司>.md` | experiences[] | 每段经历一个文件，markdown 渲染 |
| `项目作品/<项目名>.md` | projects[] | 每个项目一个文件，markdown 渲染 |
| `联系方式.yml` | contact | YAML 语法高亮 |

标准视图用同一份数据渲染为传统单栏简历，自带打印样式。两个视图内容永不漂移。

## 组件与状态

新增 `src/components/resume/` 目录：

* `ResumeView.vue`（`src/views/`）— 视图壳：读取 `resume.ts`、推导虚拟文件树、管理 IDE/标准视图切换。
* `IdeWindow.vue` — 窗口外壳：标题栏（红黄绿灯 + 标题 + 切换按钮）、底部状态栏。
* `IdeFileTree.vue` — 文件树：文件夹展开/收起、当前文件高亮。
* `IdeEditor.vue` — 标签栏 + 内容区：已打开 tabs（可关闭）、markdown 渲染与 JSON/YAML 高亮。
* `StandardResume.vue` — 传统单栏简历 + 打印样式。

状态管理：页面内部 `ref`/`composable` 即可，**不引入 Pinia store**（不跨页面共享）。标签逻辑提取为 `useIdeTabs` composable 以便测试。视图偏好持久化到 localStorage。

依赖策略：**零新依赖**。markdown 复用项目已有 markdown-it；JSON/YAML 高亮自写小型高亮器（几十行）。

## 交互细节

* 进入页面自动打开 `关于我.md` 标签，访客不会面对空编辑器。
* 点文件打开/激活标签；标签可关闭；全部关闭时显示欢迎页兜底。
* 文件夹默认**全部展开**（HR 不需要探索即可看到全部内容）。
* 首次打开 `关于我.md` 有一段克制的打字机效果：每位访客只演一次（localStorage 标记），尊重 `prefers-reduced-motion`。
* 无障碍：文件树 `role=tree` + 方向键导航；标签栏 `role=tablist`。
* 主题：IDE 窗口固定深色；标准视图跟随博客深浅色主题。
* `document.title` 设为「简历 - 站点名」。

## 边缘情况

* **小屏（<768px）强制标准视图**，附一行提示"桌面端可体验 IDE 版简历"。不做小屏残缺版 IDE。
* **打印**：`@media print` 下输出标准视图排版，隐藏 IDE 与站点导航。实现方式：标准视图 DOM 始终渲染（平时 CSS 隐藏），打印时反转显隐——不依赖打印前的视图状态。
* PDF 按钮指向 `public/` 静态文件，不做运行时存在性校验（内容维护问题）。

## 视图选择优先级

`?view=standard` 查询参数 > 小屏强制标准 > localStorage 记忆 > 默认 IDE 视图。

写入规则：只有用户**主动点击切换按钮**才写 localStorage；通过 `?view=standard` 直链进入不写（链接不应永久改变访客偏好）。

## 测试与完成标准

vitest 单测：

* 虚拟文件树推导函数（数据 → 文件命名/分组/顺序）。
* `useIdeTabs`（打开/激活/关闭/全关兜底）。
* 视图选择逻辑（上述优先级链）。
* JSON/YAML 高亮器。

完成标准：`npm run type-check` 与 `npm run test` 通过；桌面 IDE 视图、标准视图、小屏、打印四种形态手测确认。

实现范围包含种子内容：`resume.ts` 需填入占位简历数据（作者后续替换为真实内容），`public/` 下放置占位 PDF。

## 非目标（一期不做）

* 底部集成终端面板（候选三期：可敲 `skills`、`contact` 等命令的可玩终端）。
* 小屏 IDE 布局、多语言版本。
* PDF/Word 自动解析成结构化数据（评估结论：为单人低频更新的简历上 LLM 解析，性价比过低）。

---

# 二期：后台管理（2026-07-26 追加，作者已确认）

作者确认的范围：**后台上传 PDF + JSON 在线编辑，不做自动解析**。

## 后端

* 单行表 `site_resume`：`content_json`（TEXT，结构化简历 JSON）、`pdf_file`（BLOB）、`pdf_file_name`、`updated_at`。Flyway 迁移建表，**不预置数据**——后端无数据时前端回退内置配置，避免两处维护同一份内容。
* API：
  * `GET /api/public/resume` — 返回 `{ content, pdfFileName }`；无数据时 content 为 null。
  * `GET /api/public/resume/pdf` — 伺服 PDF 二进制（`application/pdf`），无文件时 404。
  * `PUT /api/admin/resume` — 保存 JSON 内容；服务端校验：合法 JSON、大小上限。
  * `POST /api/admin/resume/pdf` — multipart 上传 PDF；校验 content-type 与大小上限。
* 鉴权与 URL 前缀、DTO、异常处理全部沿用项目既有约定（以 `docs/project-conventions.md` 与现有 controller 为准）。

## 管理端

* 新增「简历管理」页：JSON 编辑器（textarea + 校验/格式化）、PDF 上传与当前文件显示、保存反馈。注册后台路由与导航。

## 公开页

* `ResumeView` 改为请求 `GET /api/public/resume`：成功且形状校验通过 → 用后端数据渲染，PDF 下载指向 `/api/public/resume/pdf`；请求失败或无数据 → 回退内置 `RESUME_DATA` 与静态 `/resume.pdf`。运行时形状校验为宽松映射（缺字段跳过该段，不整体报废）。
