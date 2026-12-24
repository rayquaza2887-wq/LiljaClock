# 莉莉娅时钟 · Lilja Clock

**一款可以用自己的视频叫醒你、在锁屏上直接停止、在桌面查看日程的 Android 闹钟。**

Android 8.0+　·　原生 Kotlin　·　[MIT](LICENSE)　·　**AI 编程 · OpenAI Codex 辅助开发**

![开源版网页预览，展示数字钟面、农历和闹钟卡片](docs/preview.png)

## 为什么做这个软件
想自己决定看见什么、听见什么。 可以用一段视频和它的原声，或者选一张照片，再独立搭配另一段音频。每个闹钟都能单独设置。
 想看一眼今天怎么安排。常亮钟面同时显示北京时间、农历、节气和休班标记。点桌面月历上带圆点的日期，直接在卡片里翻看当天的待办，无需打开应用。

## 第一次使用

1. 打开应用，按「闹钟权限」引导检查通知、精确闹钟和全屏提醒。可稍后到「设置 → 检查响铃权限」继续。
2. 在「素材」中导入本地视频、图片或音频。在「添加」里设置时间、星期和画面，选图片后可另选铃声。示例闹钟默认关闭。
3. 在编辑页点「试响」，按电源键熄屏。约 10 秒后检查视频、声音、「停止」和「贪睡 5 分钟」。锁屏显示不会解除系统屏幕锁。
4. 在「日历」中点选日期添加日程。在「设置 → 桌面小组件」中添加透明大时钟或交互月历。时钟默认 5×2 格，月历默认 4×4 格，实际尺寸取决于桌面启动器。

**如果只有声音，没有画面**，先检查「闹钟响铃」通知类别是否为高优先级。部分手机还需要单独允许悬浮窗、后台弹窗和锁屏显示。以一加 PLR110 为例，在「应用信息 → 权限管理 → 特殊应用权限」中核对「后台弹出界面」。如果系统首次询问是否允许锁屏显示，确认后请再试响一次。不同系统可能只显示横幅，重要闹钟请先在自己的设备上验证。

## 从源码运行

开源版包名为 `local.lilja.clock.oss`，与个人素材版分开安装、分开存储。仓库不含原版角色图、表情包、用户视频和签名文件。所有示例插画、表情与两段铃声由构建脚本在本机生成。

### 浏览器预览

只需 Node.js 24，无需 npm 安装依赖。运行以下命令，打开 [本地预览](http://127.0.0.1:4184/)。

```sh
node scripts/preview.mjs
```

可用环境变量 `LILJA_PORT` 改端口。网页演示数字与指针表盘、日历、素材和试响。刷新后重置，网页不会在系统后台唤醒手机，也不读取 Android 数据。另开终端运行 `node scripts/check-preview.mjs` 可检查预览资源。

### Android APK

准备好 JDK 21、Gradle **8.7**、Android SDK Platform 35、Build Tools 35.0.0 和 Node.js 24。设置 `JAVA_HOME`、`ANDROID_HOME`，并让 `gradle` 与 `node` 位于 PATH。项目使用指定版本 Gradle 随附的 Kotlin 1.9.22 编译器，不需要 Android Studio 或 Maven 下载。仓库没有附带 Gradle Wrapper。

```sh
gradle --offline assembleDebug
```

Windows 也可运行 `pwsh -File ./build.ps1`。如果 SDK 分散在不同目录，可给脚本传入两个独立的路径参数，按实际位置替换下面的示例路径。

```powershell
pwsh -File ./build.ps1 -AndroidJar "D:\Android\platforms\android-35\android.jar" -BuildToolsDir "D:\Android\build-tools\35.0.0"
```

直接调用 Gradle 时，对应参数为 `-PandroidJar=文件路径` 和 `-PbuildToolsDir=目录路径`。构建结果位于 `build/outputs/apk/debug/LiljaClock-debug.apk`。

连接一台已授权的测试设备，使用 Android SDK Platform Tools 安装并启动。

```sh
adb install -r build/outputs/apk/debug/LiljaClock-debug.apk
adb shell am start -n local.lilja.clock.oss/.MainActivity
```

本地调试签名首次构建时生成于 `.local/`，请勿提交。自行构建的 APK 可能与其他人的签名不同。卸载应用会丢失本机数据，测试更新前请确认包名和签名。

## 数据与限制
    
- 无需账号。闹钟与素材仅存本机。导入时复制文件，回收站彻底删除只移除私有副本。单文件上限 512 MB，播放格式取决于设备解码器。
- 默认可在锁屏和桌面看到日程时间与标题。可在设置关闭。联网用于校时和更新休班表，详见[隐私与权限](PRIVACY.md)。
- 时间固定为北京时间。内置 2026 年节气和休班数据，其他年份通过系统 ICU 显示农历。休班标记仅供查看，按星期重复的闹钟不会自动跳过法定假日。
- 音量相对于系统闹钟音量。连续播放上限 15 分钟，多个闹钟重叠时后到者接管播放。系统强行停止应用、限制后台或撤销权限都可能影响提醒。

## AI 编程说明

项目需求、使用场景和真机反馈来自项目发起人。**OpenAI Codex 参与了 Kotlin 与网页代码编写、构建脚本、故障定位、测试操作和文档整理。** AI 用于开发过程，应用运行时不调用大模型，也不需要 AI 服务密钥。

个人素材版曾在一加 PLR110（Android 16）上验证熄屏唤醒、视频首帧与锁屏停止。开源版采用独立包名和新签名，需重新授权。这项记录不代表所有设备或开源 APK 均已通过锁屏测试。

## 参与开发

- [模块与代码位置](BACKEND_MODULES.md) · [贡献说明](CONTRIBUTING.md) · [第三方组件和数据来源](THIRD_PARTY_NOTICES.md)
- 项目代码与示例生成脚本采用 [MIT 许可证](LICENSE)。这是独立开发的非官方项目。用户导入的图片、音频和视频由各自的权利人保留权利。

