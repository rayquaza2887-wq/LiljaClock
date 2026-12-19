# 第三方组件和数据来源

## 代码与资源

- APK 包含 [Kotlin 标准库 1.9.22](https://github.com/JetBrains/kotlin/tree/v1.9.22/libraries/stdlib)，版权归 JetBrains s.r.o. 和 Kotlin 项目贡献者所有，遵循 [Apache License 2.0](licenses/Apache-2.0.txt)。构建时会将相应许可文本复制进 APK 的 assets 目录。
- Android SDK、JDK、Gradle 与 Node.js 是构建工具，本源码包未分发这些工具。项目自己的代码、说明、图标和示例资源生成脚本见 [MIT License](LICENSE)。
- 示例背景、小太阳表情和铃声来自本项目的 [绘图脚本](scripts/art.mjs) 与 [资源生成脚本](scripts/assets.mjs)。没有使用游戏原图、角色动图、视频、录音或原项目的 Git 历史。用户自行导入的素材不在本项目授权范围内。

## 中国日历与对时

- [内置日历](app/src/main/calendar.json) 整理自 2026 年的公开日期信息。农历月首和节气参照[香港天文台公历与农历日期对照表](https://www.hko.gov.hk/tc/gts/time/calendar/pdf/files/2026.pdf)，节假日和调休参照[国务院办公厅关于 2026 年部分节假日安排的通知](https://www.beijing.gov.cn/zhengce/zhengcefagui/202511/t20251104_4258873.html)。未打包原始网页或 PDF。
- 联网时按年份读取 [NateScarlet/holiday-cn](https://github.com/NateScarlet/holiday-cn) 的节假日 JSON。仅使用返回的日期、节日名和休班标记，结果缓存在设备上。此数据源独立维护，与本项目没有隶属关系。
- 通过 `ntp.aliyun.com` 尝试校时，具体请求、保存内容及离线行为见 [隐私说明](PRIVACY.md)。
