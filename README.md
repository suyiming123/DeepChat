# DeepChat

仿微信界面的安卓 DeepSeek 客户端：填 API Key 即用，会话、人设、朋友圈本地保存；AI 能通过 **Shizuku / root / 无障碍** 操作手机，会主动发消息，界面可以自己改。Kotlin + Jetpack Compose 编写，无任何第三方统计或广告 SDK。

> 当前版本：**v1.0.0 正式版**（Android 7.0+，minSdk 24 / targetSdk 34）

## 功能特性

### 会话与消息
- 流式输出、停止生成、失败重试、`deepseek-reasoner` 思考过程折叠
- 会话置顶 / 消息免打扰、发起群聊（多个人设依次以各自身份与头像发言）
- 消息长按菜单：复制 / 引用 / 朗读（TTS）/ 编辑重发 / 多选转发 / 删除
- 引用回复、会话内查找、全局搜索（匹配消息内容）
- 表情面板、工具调用确认卡（危险操作执行前先询问）
- **自然聊天（去 AI 味）**：提示词约束为真人微信口吻，默认不用 Markdown 列表和 AI 套话
- **拟人分条发送**：短回复拆成 2–3 条气泡逐条弹出，中间显示「对方正在输入…」
- 聊天导出 Markdown（系统分享）

### 人设、记忆与朋友圈
- 多个人设：头像、名称、简介、系统提示词、温度、长期记忆、个性签名
- 自动记忆摘要：每积累约 12 条消息自动把旧对话压缩进人设记忆（兼做上下文压缩）
- 记忆条目管理（逐条删除）、人设 JSON 导入 / 导出
- 「发现」Tab 朋友圈：人设生成动态，可点赞

### 主动消息
- 空闲超过设定间隔后由人设主动发一条消息并推送通知（免打扰会话只写消息不弹通知）
- 模型可通过 `schedule_proactive {"minutes":60}` 自行约定下次主动时间
- 通知快捷回复：在通知栏直接回复，后台补一轮对话并回推
- 会话级 / 人设级开关任一打开即生效；失败自动冷却 10 分钟

### AI 工具（可单独关闭）
- 设备操作：`open_app` / `screen_text` / `tap_text` / `tap_point` / `input_text` / `key_event` / `scroll` / `open_url` / `screenshot` / `shell` / `adb` / `device_info` / `notify`
- 联网与效率：`web_search`（DuckDuckGo，失败切 Bing）/ `web_fetch` / `remind` / `notifications` / `remember` / `schedule_proactive`
- 权限路径：Shizuku（推荐，免 root）→ root（`su`）→ 应用自身权限，结果会标注实际使用的路径
- 无障碍服务用于读屏文字与点击控件；通知使用权用于读取通知栏

### 界面与个性化
- 微信 8.x 风格配色（聊天背景 #EDEDED、自己气泡 #95EC69、主色 #07C160），深色模式同步校准
- 自绘图标：启动图标、底部四个 Tab 图标、气泡小尾巴（均为项目原创矢量/位图，不包含腾讯素材）
- 时间格式微信化（今天 HH:mm / 昨天 / 星期X / M月d日）
- 自定义：我的头像、昵称、聊天背景（预设 / 自定义图片 / 压暗）、气泡配色、字号（15 / 16.5 / 18）

### 数据与工程
- 会话 / 人设 / 朋友圈 / 工具日志本地 JSON 存储；API Key 用 Android Keystore AES-GCM 加密
- 全量备份与恢复（zip：会话、人设、日志、朋友圈、图片），通过系统文件选择器导入导出
- Token 用量统计（流式请求开启 `include_usage`），「我」页与设置页显示累计输入 / 输出
- 多模型支持：内置 `deepseek-chat` / `deepseek-reasoner`，可添加任意模型名 + 独立 Base URL
- 首次启动三步引导页

## 安装

前往 [Releases](../../releases) 下载最新 APK：

| 文件 | 说明 |
| --- | --- |
| `DeepChat-1.0.0-release.apk` | 推荐，体积小（~10.6 MB），v2 签名 |
| `DeepChat-1.0.0-debug.apk` | 调试版（~16.3 MB） |

```bash
adb install -r DeepChat-1.0.0-release.apk
```

或把 APK 传到手机直接点击安装（需允许「安装未知应用」）。

首次使用：打开 App → 按引导填写 DeepSeek API Key（设置 → 接口）→ 测连接 → 开始聊天。设备控制相关能力按需授予：无障碍服务、通知使用权、Shizuku 授权。

## 从源码构建

环境要求：**JDK 17**、**Android SDK 34**（platforms;android-34、build-tools;34.0.0）、Gradle 8.7（仓库自带 Gradle Wrapper）。

```bash
# Linux / macOS
./gradlew :app:assembleRelease
# Windows
gradlew.bat :app:assembleRelease
```

Windows 下也可以用一键脚本（会自动设置本地 toolchain 环境变量并输出到 `dist/`）：

```powershell
.\build-apk.ps1
```

产物位于 `app/build/outputs/apk/release/app-release.apk`。首次构建前请确保已通过 `ANDROID_HOME` 环境变量或 `local.properties` 的 `sdk.dir` 指定 Android SDK 路径。

## 项目结构

```
app/src/main/java/com/deepwechat/app/
├── MainActivity.kt          # 入口 Activity
├── DeepApp.kt               # Application：通知渠道、Worker 初始化
├── ChatViewModel.kt         # 核心状态：流式对话、工具循环、群聊、主动消息、记忆摘要、备份
├── DeepShellService.kt      # Shizuku UserService：在 shell 进程执行命令
├── data/
│   ├── Models.kt            # ChatMessage / Conversation / Persona / Moment / ToolCall
│   ├── AppSettings.kt       # SharedPreferences + Keystore 加密 API Key + 模型配置
│   ├── Store.kt             # JSON 持久化与备份恢复
│   ├── DeepSeekClient.kt    # SSE 流式 / 非流式请求、usage 解析
│   ├── ToolProtocol.kt      # tool 代码块协议与工具文档
│   ├── DeviceTools.kt       # 设备操作 / 联网 / 提醒 / 通知等工具实现
│   ├── Prompts.kt           # 系统提示词、主动消息提示词、时间格式
│   ├── ReplySplitter.kt     # 拟人分条发送拆分器
│   ├── ProactiveRunner.kt / ProactiveWorker.kt  # 主动消息调度
│   ├── Notifier.kt / ReplyReceiver.kt / NotifListener.kt  # 通知与快捷回复
│   ├── AgentAccessibility.kt / ShizukuShell.kt  # 无障碍 / Shizuku
│   ├── WebTools.kt / Tts.kt / ImageStore.kt / RemindWorker.kt
├── ui/
│   ├── AppRoot.kt           # 导航、底部 Tab、引导页门控、生命周期刷新
│   ├── ChatListScreen.kt    # 微信式会话列表（置顶 / 免打扰 / 搜索 / 发起群聊）
│   ├── ChatScreen.kt        # 聊天页、消息气泡、长按菜单、输入栏、表情面板
│   ├── SettingsScreen.kt / PersonaScreen.kt / CustomizeScreen.kt
│   ├── ToolsScreen.kt / PrivilegedScreen.kt / OnboardingScreen.kt
│   ├── Components.kt / Markdown.kt / theme/Theme.kt
└── res/                     # 自绘启动图标、主题色、无障碍文案
```

## 权限与隐私

- 所有会话、人设、朋友圈与设置均保存在本机应用私有目录；API Key 通过 Android Keystore 加密后保存
- 网络仅用于：请求你配置的模型接口（默认 DeepSeek）、`web_search` / `web_fetch` 工具、从网页抓取内容时访问对应站点
- 设备控制工具仅在你授权（Shizuku / root / 无障碍 / 通知使用权）并开启「允许 AI 操作手机」后可用；危险操作可设为执行前弹窗确认
- 项目不包含任何统计、广告或远程配置 SDK

## 说明

- 界面风格致敬微信 8.x，但启动图标、Tab 图标、气泡等全部为项目自绘素材，仓库不包含任何腾讯素材；DeepChat 与腾讯公司无关
- 仓库内 `keystore/debug.keystore` 为 Android 公开调试签名（口令 `android`），仅用于让 Release 构建开箱即用；上架应用商店请替换为自己的正式签名
- 正式版沿用内测版本号 **1.0.0（versionCode 9）**，此前安装过 1.5.x 内测包（versionCode 8）的设备可直接覆盖安装

## 许可证

[MIT](LICENSE)
