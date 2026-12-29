# PersonAI 项目地图

[小培的产品待办与验收标准](TODO.md) · [文件依赖图](architecture.svg)

第一次读代码，先沿着图中间的 **`ChatScreen → ChatViewModel → ChatRepository`** 往下看：页面接收点击，ViewModel 决定下一步做什么，仓库负责读写数据和请求模型。再沿虚线往回看：ViewModel 更新界面状态，Compose 根据状态刷新消息。

[![PersonAI 文件依赖图：左边是公式渲染，中间是聊天，右边是设置，底部是存储和网络](architecture.svg)](architecture.svg)

点击图片可放大。图中只画主要调用关系。**创建对象**和**使用对象**有时发生在不同文件里：例如 `ChatViewModel` 创建 `ChatApiClient`，把它交给 `ChatRepository`，真正调用 `streamChat()` 的是仓库。

## 跟一次「发送」读代码

假设你发了一张图片，问「这一步为什么能这样替换？」。

1. **选图**：[ChatScreen.kt](../app/src/main/java/com/euuen/personai/ui/chat/ChatScreen.kt) 打开系统选择器，显示预览。[ChatViewModel.kt](../app/src/main/java/com/euuen/personai/ui/chat/ChatViewModel.kt) 调用 [AttachmentStore.kt](../app/src/main/java/com/euuen/personai/data/attachment/AttachmentStore.kt) 导入文件，把待发送附件放进 `ChatUiState.pendingAttachments`。
2. **点击发送**：`ChatViewModel` 协调会话创建和消息发送。[ChatRepository.kt](../app/src/main/java/com/euuen/personai/data/ChatRepository.kt) 的 `insertUserMessage()` 保存用户消息，并用消息 ID 关联附件记录。
3. **组装上下文**：`buildHistory()` 取当前会话最近 40 条消息，再过滤错误消息和没有附件的空消息。遇到附件就调用 `AttachmentStore.buildContentParts()`。因此历史图片也可能随新问题再次发给模型服务商。
4. **接收回复**：仓库的 `streamReply()` 调用 [ChatApiClient.kt](../app/src/main/java/com/euuen/personai/data/remote/ChatApiClient.kt)。它用 OkHttp 发请求，把服务端持续发来的 SSE 数据转换为 `StreamEvent`。`ChatViewModel.streamAssistantForConversation()` 收到 `Delta` 时追加文字，更新 `streamingText`，聊天页就能逐段显示回复。
5. **保存回复**：流结束后，ViewModel 让仓库把累积的回复写入 Room。数据库查询通过 `Flow` 通知订阅者，界面改为显示历史消息。用户中途停止时，已经收到的非空内容也会保存。

这里有两种容易混淆的状态：`streamingText` 是正在生成的临时文本，`messages` 是从数据库观察到的消息列表。排查「生成时正常，重新打开后不见了」，可以从第 5 步开始。

## 跟一条中文公式读代码

例如收到 `\[\boxed{\text{可用 } x=a\sin t}\]`。先看左侧橙色区域：

| 文件 | 负责什么 | 什么问题先看这里 |
| --- | --- | --- |
| [MathPreprocessor.kt](../app/src/main/java/com/euuen/personai/ui/markdown/MathPreprocessor.kt) | 在 CommonMark 解析前提取公式，留下占位符，跳过代码区域 | 分隔符未识别、代码里的 `$` 被当成公式 |
| [MarkdownCache.kt](../app/src/main/java/com/euuen/personai/ui/markdown/MarkdownCache.kt) | 调用预处理器和 CommonMark 生成文档；用 JLaTeXMath 和 `MathCanvas` 绘制公式位图 | 刚修复的框内汉字空心、公式重复绘制 |
| [MarkdownText.kt](../app/src/main/java/com/euuen/personai/ui/markdown/MarkdownText.kt) | `MarkdownContent()` 遍历文档，排版段落、列表、表格和代码；把公式放进行内占位或可横向滚动的独立行 | 行内公式对不齐、段落间距不合适 |
| [CodeSyntaxHighlighter.kt](../app/src/main/java/com/euuen/personai/ui/markdown/CodeSyntaxHighlighter.kt) | 给代码块中的关键字、字符串等添加颜色，由 `MarkdownText.kt` 调用 | 代码颜色或语言识别不正确 |

`ChatScreen.MessageList()` 还会在后台预热附近消息的缓存。已完成文档按原文缓存，公式位图按「公式内容、行内或行间、颜色、像素字号」缓存。它们只存在于内存中，重启后由消息原文重新生成。

## 记忆如何跨对话使用？

侧栏「记忆」打开 [MemoryScreen.kt](../app/src/main/java/com/euuen/personai/ui/memory/MemoryScreen.kt)。用户可以分类搜索、按日期回顾日记、增删改记忆，或点击消息下的「记住这条」。手动保存的记录受保护。所有模型账号共享同一个本地记忆库。

- [MemoryEntity.kt](../app/src/main/java/com/euuen/personai/data/local/MemoryEntity.kt) 和 [MemoryDao.kt](../app/src/main/java/com/euuen/personai/data/local/MemoryDao.kt) 对应 Room v6 的 `memories` 表，近况 7 天、心情 2 天后停止注入，仍可在已过期列表查看。
- [MemoryPrompts.kt](../app/src/main/java/com/euuen/personai/data/memory/MemoryPrompts.kt) 定义整理提示词、JSON 操作格式和对话背景筛选。`ChatRepository.buildHistory()` 在普通消息前加入相关记忆，向当前服务商发送。
- [MemoryRepository.kt](../app/src/main/java/com/euuen/personai/data/memory/MemoryRepository.kt) 在新回复成功后使用本轮模型额外请求整理用户文字和部分已有记忆，校验后写入数据库。记忆页可关闭自动整理或关闭全部对话记忆。删除会话不会自动删除独立保存的记忆。

## 其他文件怎么找？

### 入口、设置和外观

| 文件 | 职责与依赖 |
| --- | --- |
| [AndroidManifest.xml](../app/src/main/AndroidManifest.xml) | 声明启动 Activity、网络权限和 FileProvider；[file_paths.xml](../app/src/main/res/xml/file_paths.xml) 限定可分享的附件目录。 |
| [MainActivity.kt](../app/src/main/java/com/euuen/personai/MainActivity.kt) | Android 入口。应用 `PersonAITheme`，获取两个 ViewModel，用 `showSettings` 切换聊天页和设置页。 |
| [SettingsScreen.kt](../app/src/main/java/com/euuen/personai/ui/settings/SettingsScreen.kt) | 添加、编辑和删除账号。每个账号独立保存服务商、地址、密钥和模型列表。 |
| [SettingsViewModel.kt](../app/src/main/java/com/euuen/personai/ui/settings/SettingsViewModel.kt) | 维护编辑草稿，切换服务商或修改地址时清空密钥。通过 `ChatApiClient.listModels()` 请求 `GET {baseUrl}/models`，也可手动填写模型 ID。 |
| [SettingsRepository.kt](../app/src/main/java/com/euuen/personai/data/settings/SettingsRepository.kt) | 用 DataStore 保存 `AccountBook`，按账号 ID 区分同一服务商的多个账号，恢复上次选中的账号与模型。旧版配置首次写入时转换为账号。 |
| [ModelPicker.kt](../app/src/main/java/com/euuen/personai/ui/chat/ModelPicker.kt) | 聊天顶栏按账号分组展示模型，支持搜索和刷新。发送时使用当时选中的账号，切换后下一次请求使用新账号，并携带当前会话历史。 |
| [Theme.kt](../app/src/main/java/com/euuen/personai/ui/theme/Theme.kt) | 选择深浅色或动态配色，组合 [Color.kt](../app/src/main/java/com/euuen/personai/ui/theme/Color.kt) 的色值与 [Type.kt](../app/src/main/java/com/euuen/personai/ui/theme/Type.kt) 的文字样式。 |
| [PersonAiIcons.kt](../app/src/main/java/com/euuen/personai/ui/icons/PersonAiIcons.kt) | 页面中使用的 Compose 矢量图标。桌面启动图标在 [res](../app/src/main/res/) 的 `drawable` 和 `mipmap-*` 目录。 |

### Room 数据库：一条消息和它的图片分别存在哪？

[AppDatabase.kt](../app/src/main/java/com/euuen/personai/data/local/AppDatabase.kt) 定义数据库、版本迁移和三个 DAO 的入口。**Entity 描述一行有哪些字段，DAO 定义如何查询或修改这些行。**

| 表 | 行结构 | 读写接口 | 用途 |
| --- | --- | --- | --- |
| `conversations` | [ConversationEntity.kt](../app/src/main/java/com/euuen/personai/data/local/ConversationEntity.kt) | [ConversationDao.kt](../app/src/main/java/com/euuen/personai/data/local/ConversationDao.kt) | 侧栏会话标题、更新时间 |
| `messages` | [ChatMessageEntity.kt](../app/src/main/java/com/euuen/personai/data/local/ChatMessageEntity.kt) | [ChatMessageDao.kt](../app/src/main/java/com/euuen/personai/data/local/ChatMessageDao.kt) | 用 `conversationId` 找出一个会话中的消息 |
| `attachments` | [AttachmentEntity.kt](../app/src/main/java/com/euuen/personai/data/local/AttachmentEntity.kt) | [AttachmentDao.kt](../app/src/main/java/com/euuen/personai/data/local/AttachmentDao.kt) | 用 `messageId` 找出一条消息的附件类型、文件路径等信息 |

例如，一条带两张图片的消息对应 **1 条消息记录、2 条附件记录和 2 个文件**。记录在 `databases/personai.db`，文件由 `AttachmentStore` 管理，放在应用私有目录 `files/attachments/`。

### 构建和测试

| 想做什么 | 打开哪里 |
| --- | --- |
| 看模块和依赖下载仓库 | [settings.gradle.kts](../settings.gradle.kts)；项目级插件声明见 [build.gradle.kts](../build.gradle.kts) |
| 改 SDK、应用 ID 或添加库 | [app/build.gradle.kts](../app/build.gradle.kts) 引用 [libs.versions.toml](../gradle/libs.versions.toml) 中的版本和别名 |
| 排查 Gradle 同步 | [gradle-wrapper.properties](../gradle/wrapper/gradle-wrapper.properties) 控制 Gradle 版本和下载地址；[gradle.properties](../gradle.properties) 配置构建选项 |
| 看现有测试 | [ExampleUnitTest.kt](../app/src/test/java/com/euuen/personai/ExampleUnitTest.kt) 在电脑上测试 Markdown、公式提取和代码高亮；[ExampleInstrumentedTest.kt](../app/src/androidTest/java/com/euuen/personai/ExampleInstrumentedTest.kt) 是设备端测试入口 |
