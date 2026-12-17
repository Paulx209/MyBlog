# 作者状态采集

采集器在作者的 Windows 电脑上运行，读取前台应用、空闲/锁屏状态及播放器信息。
后端接收心跳后保存状态，网页读取 `/api/presence`。部署网站不会自动迁移本机采集器。

## 云端连接

IP 预览阶段使用 SSH 加密隧道：

`Windows 采集器 → 127.0.0.1:18081 → SSH → 云端 127.0.0.1:8080/api/presence`

服务器使用独立的 `presence-report` SSH 用户，只允许转发到后端端口，不能登录 shell，
也不能转发数据库或创建远程监听。配置模板在 `deploy/ssh/presence-report.conf`。
公钥授权项使用 `restrict,port-forwarding,permitopen="127.0.0.1:8080"`；私钥仅留在本机。

本机配置位于 `%LOCALAPPDATA%\EtgeBlog\Presence\cloud.json`，包含以下字段：

| 字段 | 用途 |
| --- | --- |
| `host`、`user` | 服务器地址及专用 SSH 用户 |
| `localPort` | 本机回环端口，目前为 18081 |
| `privateKeyPath` | 专用 SSH 私钥文件 |
| `knownHostsPath` | 已核对服务器指纹的 known_hosts 文件 |
| `tokenPath` | 当前 Windows 用户通过 DPAPI 加密的上报令牌文件 |

私钥和令牌目录仅授予当前 Windows 用户访问权。令牌与服务器的
`BLOG_PRESENCE_REPORT_TOKEN` 一致，通过已验证的 SSH 连接配置，不能写进仓库、命令行或日志。
令牌文件使用 `ConvertFrom-SecureString` 保存；读取时去掉文件末尾换行后再解密。

安装或重新启动当前用户的登录自启动：

```powershell
& .\tools\presence-collector\install-cloud-autostart.ps1
```

安装会等待旧采集器退出，再替换原有的 `SonicgeBlogPresenceCollector` 登录启动项。
登录时由 `watch-cloud-presence.ps1` 启动守护程序。守护程序每 5 秒检查 SSH 和采集进程，
每 25 秒验证隧道内的状态接口，连续两次失败时重建连接。检测到超过 20 秒的运行间隔时立即探测，
失败即重连。守护程序意外退出后，外层监视器清理其专用隧道并用 3 至 30 秒的退避间隔重启。
SSH 仍使用固定主机指纹、连接超时和保活。
默认每 60 秒上报，空闲超过 5 分钟或锁屏时停止心跳；服务端最后心跳超过 3 分钟后显示离线，
最近活动保留 24 小时。重新登录后的启动依赖 Windows 当前用户登录，电脑关闭时不会显示在线。

日志在 `%LOCALAPPDATA%\SonicgeBlog\cloud-*.log`，记录连接错误、上报成功或空闲/锁屏暂停，
不记录上报令牌。守护程序的启动、重试和停止时间见 `cloud-runner.log`，达到 1 MB 后保留上一份。
只有白名单应用类型、通用应用名称及可选音乐信息会公开，不上传原始窗口标题和文件路径。

## 第二版名片

旧登录项指向的 run-cloud-presence.ps1 也会在下次登录时启动监视器。旧服务端若返回 404，挥手轮询会暂停一小时，活动上报照常运行。
服务端完成 V15、V16 迁移并更新接口后，可运行上面的安装脚本立即重启采集器。
活动足迹按北京时间采样，每分钟最多一个分类，浏览器统一记为浏览。超过七个自然日的记录在启动时和每天零点删除。
没有采样的时间留空。历史记录只包含分类和分钟。

音乐分享默认关闭，在项目根目录用 PowerShell 切换。

```powershell
.\tools\presence-collector\set-music-sharing.ps1 -Mode On
.\tools\presence-collector\set-music-sharing.ps1 -Mode Off
```

切换会在下一次活跃上报时生效。开启后采集当前 Windows 媒体会话提供的歌曲、歌手和封面，
排除浏览器会话，封面重新编码成 128×128 的 JPEG，无封面时显示唱片图标。
歌曲链接前往网易云音乐搜索，播放器不提供曲目 ID 时不猜测具体歌曲链接。

访客每五分钟可挥手一次，同一 IP 每五分钟最多六次。单实例内存队列最多保留 100 次、一小时，
服务重启时未送达的挥手会清空。采集器约每 15 秒读取一次计数，合并显示 Windows 通知，
成功提交给系统后在下次轮询确认。系统免打扰设置可能抑制横幅，可在通知中心查看。
个人名片前台不持有上报令牌。

停止并移除登录启动：

```powershell
& .\tools\presence-collector\uninstall-autostart.ps1 -KeepToken
```

启动器约 5 秒内退出并关闭自己创建的子进程。卸载不会删除 DPAPI 文件、SSH 私钥或服务器授权；
需要撤销权限时，移除服务器对应公钥并轮换上报令牌。

## 检查

查看 `http://120.48.95.54/api/presence` 的 `online` 和 `lastSeenAt`；
活跃时 `lastSeenAt` 应持续更新。无令牌的 POST 应返回 401。
停止本机专用 SSH 子进程后，启动器应重连，之后的心跳应继续更新。
网站前端每次打开封面或页面时的状态刷新规则由前端控制，不需要修改数据库来模拟在线。
