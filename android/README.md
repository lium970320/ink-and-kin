# 书中人直连 · Android（v1.2.13）

这是「书中人（Ink & Kin）」自托管服务器的 Android 原生客户端，基于 Kotlin 2.0、Jetpack Compose 与 Material 3 构建。当前版本为 **1.2.13（`versionCode = 16`）**，应用包名为 `com.inkandkin.lanchat`，支持 Android 8.0（API 26）及以上系统。

## 核心能力

1. **双服务端协议无缝保存与切换**
   - 同时支持 **书中人**（UDP `30003`、`INK_AND_KIN_DISCOVER`、`ink-and-kin://pair`）与 **Mirrai 1.x**（UDP `30002`、`MIRRAI_DISCOVER`、`mirrai://pair`）移动服务。
   - 按服务类型与服务端地址独立隔离本地会话令牌与消息缓存，可在「设置中心 → 连接与更新」中一键切换。
2. **内置离线双模二维码扫描器**
   - 基于 CameraX 与 ZXing 构建，无 Google Play 服务依赖，离线可用。
   - 支持实时相机扫码（含手电筒开关）与相册二维码识别，兼容网页配对二维码（`/api/mobile/pair/landing?code=...`）、直连唤醒链接（`ink-and-kin://pair` / `mirrai://pair`）及服务端地址二维码。
3. **对话与陪伴工作台**
   - 支持实时文字、语音消息、图片发送、引用回复、分段场景对白展示以及单条/多选消息删除与上下文同步。
   - 内置「陪伴工作台」面板，支持长期记忆管理、消息上下文纳入控制与全文检索、原著资料库查询、运行链路诊断。
   - 内置「剧本记忆中枢」，支持按剧本独立管理前情摘要、剧情线索、人物说明与已确认事实（包含未进入的剧本），不中断当前聊天。
4. **分身大厅、沉浸剧场与数据洞察**
   - **分身大厅**：支持统计总览、快速创建分身、素材上传蒸馏、六维画像编辑与告别信留档。
   - **沉浸剧场与角色生活频道**：内置及自定义剧场管理、提示词草稿生成；多角色生活频道创建、导演引导批注及单拍/连续推进。
   - **关系日记与数据洞察**：支持按角色阅读/生成日记、补齐缺失日期以及查看互动趋势统计。
5. **设置中心与应用内更新**
   - 支持 AI 模型供应商与多级中转站管理（兼容 OpenAI 兼容协议中转站的 `default` / `fast` / `ultrafast` 生成速度档位）、连通测速、全局对话参数、账户资料与 JSON 备份导出。
   - 当已连接服务器提供自建安装包更新信息时，支持应用内校验大小、SHA-256、包名、版本号与签名并拉起系统安装界面。

## 连接电脑与在双端之间切换

1. 在电脑端服务器上显式开启手机直连，确保手机与服务器处于同一受信网络（跨网访问请使用有效 HTTPS 地址）。
2. 打开 App，选择局域网自动发现的服务器、手动输入服务地址，或扫描电脑端「设置 → 手机直连」页面展示的配对二维码，核对服务器信息后完成配对或账号登录。
3. 如需同时连接多个实例（包括在书中人与 Mirrai 1.x 服务端之间切换），在 **设置中心 → 连接与更新** 中添加新服务器或直接切换。切换服务器时会清理上一台服务器的角色与本地消息缓存，再从当前服务器同步；首次使用新服务器须重新认证。
4. 客户端仅在读取当前已连接实例的 `/uploads/` 受保护媒体路径时附带登录令牌，退出登录后自动清除本地会话与聊天缓存。

## 从源码构建

### 构建环境要求

- JDK 17
- Gradle 8.10.2
- Android SDK Platform 35（`compileSdk = 35`、`targetSdk = 35`、`minSdk = 26`）
- Android SDK Build-Tools 35.0.0

### 构建与测试步骤

建议在非云盘同步的本地工作目录中构建，显式配置 `JAVA_HOME`、`ANDROID_HOME` 与 `GRADLE_USER_HOME`（以及可选的 `TEMP`/`TMP`），并在 `android/` 目录下执行：

```sh
# 运行全部 JVM 单元测试
gradle --no-daemon :app:testDebugUnitTest

# 构建 Debug APK（使用本机默认调试签名）
gradle --no-daemon :app:assembleDebug

# 构建未签名的 Release APK
gradle --no-daemon :app:assembleRelease
```

构建产物位于 `app/build/outputs/apk/debug/` 与 `app/build/outputs/apk/release/`。

### 可选发布签名配置

本仓库不包含任何签名密钥或本机密钥路径。如需直接构建已签名的 Release 包，可在外部安全目录准备 JSON 配置文件（包含 `storeFile`、`storePassword`、`keyAlias`、`keyPassword` 字段），并在构建时通过 Gradle 属性或环境变量显式传入：

```sh
# 方式一：Gradle 属性
gradle --no-daemon :app:assembleRelease -PreleaseKeystoreConfig=/path/to/android-keystore.json

# 方式二：环境变量
ANDROID_RELEASE_KEYSTORE_CONFIG=/path/to/android-keystore.json gradle --no-daemon :app:assembleRelease
```

未提供有效配置时，默认仅对 `debug` 变体使用本地调试签名，`release` 变体保持未签名状态，请勿将密钥文件、本机路径或构建产物提交到代码仓库。
