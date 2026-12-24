# Craft Companion (Android)

面向 Craft 个人知识库（WAL Inbox 模式）的纯原生 Android 极简伴侣，零后端、零部署，直连 Craft Connections API。

## Phase 1 核心能力

- **透明悬浮极速采集**：桌面独立「Craft 速记」图标 + 状态栏下拉磁贴（Quick Settings Tile），打开自动聚焦弹键盘，自动附带 `- [YYYY-MM-DD]` 日期前缀。
- **系统分享直达**：支持从浏览器、公众号、小红书、B 站等 App 分享链接/文本至 `发送到 Craft Inbox`，自动识别标题与 URL 并支持补充一行批注。
- **本地 Outbox 离线队列**：写入先落 Room SQLite（<50ms 即关闭弹窗），进程内即时同步 + WorkManager 网络约束指数退避兜底，FIFO 串行防重。
- **连接配置与迁移**：内置连通性校验（空间名 + Inbox 文档校验）与配置 JSON 导入/导出，关闭系统云备份以保护本机 Token。

## 本机构建

需配置 OpenJDK 17 与 Android SDK（`local.properties` 指向本机 SDK 路径）：

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

产物位于 `app/build/outputs/apk/debug/app-debug.apk`。

## 本地凭证约定

如需让 **Debug 构建**开箱即连（无需每次重装手填），可复制模板文件（已被 `.gitignore` 忽略）：

```bash
cp local.craft.properties.example local.craft.properties
```

仅 `debug` 构建会自动将 `local.craft.properties` 注入为首次启动默认值，`release` 构建始终为空。切勿将真实 API URL 或 Bearer Token 提交至 Git 仓库。
