# Craft Companion (Android)

面向 **Craft 个人知识库（WAL 异步消费队列模式）** 的纯原生 Android 极简伴侣。**100% 零后端、零部署**，直连 Craft Connections REST API（当前版本 `v1.0.0`，R8 混淆压缩正式包约 `3.4 MB`）。

## 界面预览

| 透明悬浮极速采集 | Inbox 队列 & 液态玻璃底栏 | 120Hz 微缩纸面文档墙 | 全屏纸面阅读 & 轻编辑 |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/01-quick-capture.png" width="200" alt="透明悬浮极速采集" /> | <img src="docs/screenshots/02-inbox-queue.png" width="200" alt="Inbox 队列与液态玻璃底栏" /> | <img src="docs/screenshots/03-docs-wall.png" width="200" alt="双列微缩纸面文档墙" /> | <img src="docs/screenshots/04-reader-edit.png" width="200" alt="全屏纸面阅读" /> |

> 截图均来自 Android 15 模拟器与本地脱敏示例数据（不含真实个人笔记与凭证）。

## 设计理念与 80/20 边界

- **采集（Write）与推理（Compute）解耦**：移动端专注「**3 秒无脑写入 Inbox**」与「**高频活文档离线阅读 / 单块轻编辑**」，把长文排版精修与 AI 异步归并（Async GC）留给桌面端原生 Craft，彻底避开重链路与心理负担。
- **克制的非目标（Out of Scope）**：刻意不做重型富文本块编辑器（无块拖拽、无表格结构编辑、无封面字体排版），不做 CRDT 实时协同冲突合并，并按 KISS 原则砍掉了低频 Tasks 待办模块。

## 核心能力（v1.0.0）

- **全场景 3 秒极速采集**：
  - 支持应用内 `+` 按钮、桌面独立「Craft 速记」图标（含 App Shortcuts）、下拉控制中心快捷磁贴（Quick Settings Tile）、**纯原生双态自适应桌面小组件**（`2×1` 及以上呈现纸面胶囊条，`1×1` 自动切为零文字四象限闪电方卡，点击直拉透明浮窗无大图标闪屏）。
  - 注册系统 `ACTION_SEND`（`text/plain`）分享菜单直达 `发送到 Craft Inbox`，自动识别标题与 URL 并以全周细描边链接卡呈现，支持补充一行批注一键入队。
  - 打开即聚焦弹出键盘，自动拼接 `- [YYYY-MM-DD]` 日期前缀，写完即关不打断当前操作。
- **本地 Outbox 离线队列与零闪烁同步**：
  - 写入先落本地 Room SQLite（`<50ms` 关闭浮窗），进程内即时发送 + `WorkManager` 网络约束指数退避重试兜底，FIFO 串行防重。
  - 远端写入成功后遵循「**先刷新本地 `cached_docs` 缓存，再标记 `SYNCED`**」，消除条目先消失再闪现的跳动感；仅在离线滞留或失败时低调露出顶部状态条。
- **120Hz 微缩纸面文档墙与全局检索**：
  - 原生 `LazyVerticalGrid` 双列微缩纸面卡片墙：滑动静止后限流（并发 `≤ 3`）防抖（`260ms`）批量落盘微缩预览，后台线程预解析 `@Immutable` UI 模型，保障丝滑滚动。
  - 去除星标、时间与离线绿点干扰，仅保留标题与 `7.5sp` 装饰性微缩正文，支持**长按震动置顶**。
  - 顶栏支持本地标题秒滤 + `350ms` 防抖远端高亮检索；横向目录胶囊自动递归收集子文件夹并发拉取合并。
- **全屏纸面阅读与单块轻编辑**：
  - 基于本地 SWR 全文缓存与呼吸骨架屏，冷加载无白卡转圈。
  - 无外框出版级纸面排版：支持有序/无序列表、多行引用、代码块一键复制、样式 A 链接卡、Coil 圆角图片、表格 Markdown 加粗与 `\|` 转义，并借助 `/blocks/search` 的 `pageBlockPath` 支持表格单元格内嵌子页面与常规子页面点击钻入。
  - 轻点任意段落呼出纯净纸面轻编辑 Sheet（修改 / 下方插一段 / 低调灰垃圾桶二次确认删除），阅读页右下角提供悬浮笔图标快捷续写。
- **Craft 纸面质感与克制的 AGSL 液态玻璃底栏**：
  - 对齐 Craft 浅色暖灰画布 + 纯白纸面卡片与温润深色模式，支持「系统 / 浅色 / 深色」三档主题切换。
  - Android 13+ 原生 AGSL `RuntimeShader` 三层光学折射与果冻物理动力学**仅用于底部 3 图标纯单色导航栏**（可在设置页开关），其余卡片、速记浮窗、分享卡与编辑 Sheet 均坚持 100% 不透明纯净纸面。
  - 下拉刷新内置无背景纯矢量彩蛋动效（薯条 → 汉堡 → 冰可乐轮换）。
- **极简连接配置与换机迁移**：
  - 收敛为单行 Craft 连接状态摘要，点击弹层自动探测校验（空间名 + Inbox 文档）并保存。
  - 内置独立 Bottom Sheet 支持配置 JSON 导出 / 导入与「默认启动页（Inbox / 文档）」切换；关闭系统云备份（`android:allowBackup="false"`）以保护本机 Token。

## 技术栈与本地数据模型

- **基础平台**：Kotlin `2.1.0` · JDK `17` · AGP `8.7.3` · `minSdk 29`（Android 10）/ `targetSdk 35`（Android 15）
- **UI 与动效**：Jetpack Compose（Material 3）· Haze `1.5.2` + Android 13+ 原生 AGSL `RuntimeShader` · Coil `2.7.0` · 原生 `AppWidgetProvider`
- **数据与同步**：Room `2.6.1`（Schema v3，含 `MIGRATION_1_2` / `MIGRATION_2_3` 无损迁移）· Preferences DataStore · WorkManager `2.10.0` · OkHttp `4.12.0` · Kotlinx Serialization `1.7.3`

### Room v3 本地数据库表

| 表名 | 核心用途 |
| :--- | :--- |
| `outbox_items` | 离线发件箱队列（`PENDING` / `SENDING` / `SYNCED` / `FAILED`），保障弱网/断网永不丢字 |
| `cached_docs` | 活文档与 Inbox 全文 JSON 的本地 SWR 缓存 |
| `doc_index` | 文档墙索引、置顶状态与 `preview_json` 微缩预览缓存 |
| `cached_folders` | 目录树及客户端递归合并用的 `descendant_ids_csv` 缓存 |

## 快速配置

1. 在 Craft 桌面端 / Web 端打开 **Connections**，创建一个面向个人知识库的 API 连接，获取：
   - **Base URL**（形如 `https://connect.craft.do/links/<your-link-id>/api/v1`）
   - **Bearer Token**（`pdk_...`）
   - **Inbox Document ID**（固定 WAL 收件箱文档的 `rootBlockId`）
2. 打开 App 进入底部最右侧 **设置** Tab，点击 Craft 连接摘要填入上述信息并自动校验保存，或通过「导入配置 JSON」一键迁移。

## 本机构建与测试

需配置 OpenJDK 17 与 Android SDK（`local.properties` 指向本机 SDK 路径）：

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```

- Debug APK：`app/build/outputs/apk/debug/app-debug.apk`
- Release APK：`app/build/outputs/apk/release/app-release.apk`（开启 R8 混淆与资源收缩）

## 本地凭证与正式签名隔离约定

切勿将真实 API URL、Bearer Token 或正式签名密钥提交至 Git 仓库（均已加入 `.gitignore` 忽略）。

### Debug 默认凭证

如需让 **Debug 构建**开箱即连（无需每次重装手填），可复制模板文件并填入真实配置：

```bash
cp local.craft.properties.example local.craft.properties
```

仅 `debug` 构建会将 `local.craft.properties` 注入为首次启动默认值；`release` 构建始终将内置默认凭证置空。

### Release 本地签名

如需构建带正式签名的 Release APK，请在项目根目录创建 `keystore.properties` 并配置以下字段（配合本地 keystore 文件）：

```properties
storeFile=release.keystore
storePassword=<your-store-password>
keyAlias=<your-key-alias>
keyPassword=<your-key-password>
```
