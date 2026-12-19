# 本机业务模块
本版从零新增以下模块，位置均相对于 app/src/main/kotlin。MainActivity 组合界面与模块，Node 只服务静态文件及准备构建资源。

|模块|文件与公开入口|职责、依赖及数据归属|
|---|---|---|
|对时|Clock.kt · Clock.now / sync / status|使用 NTP、设备时钟和私有 time 偏移及状态，系统改时后作废偏移|
|日历|CalendarData.kt · CalendarData.day / refresh|读取内置中国日历、系统 ICU 和 HTTPS 节假日更新，独占 calendar 缓存。向钟面提供当前节气，向 MonthSheet 提供当天节气、农历及休班标记。月历只读查询 Alarms.list，按北京时间显示待响闹钟。|
|叫醒|Alarms.kt · Alarms.save / register / fire / snooze，AlarmReceiver，RingAccess.kt，RingService.kt，RingActivity.kt|保存 alarms 中的时间、星期、开关、画面 media、单独的铃声 sound 与贪睡时间。旧版音频绑定读取时兼容。图片和声音独立生效，视频播放原声。Clock 和 AlarmManager 负责定时。RingAccess 检查通知通道、全屏提醒和可选锁屏权限。RingService 持有当前响铃、播放和通知，RingActivity 负责锁屏显示和视频画面。首页、通知和响铃页共用 finishRing 停止或贪睡。|
|素材仓库|Library.kt · Library.items / importFile / image / setTrashed / purge|读取系统文档选择器、APK 素材清单和私有 media 文件及索引。表情由按钮单独取用。MainActivity 在移入回收站时解除绑定并切换背景。trash 中 true 表示可恢复，false 表示内置素材已从本机列表永久移除。彻底删除导入项时仅清理对应的私有副本和索引。|
|设置|Options.kt · Options，PermissionGuide.kt · PermissionGuide|私有 options 保存音量、常亮、按钮表情规则、主题、表盘类型、背景选择、轮播开关、首次权限引导展示记录和通知申请记录。首次打开及设置页共用权限引导，RingAccess 读取系统实时授权状态并处理各项申请。厂商后台弹窗和锁屏权限由用户在系统中确认，不缓存授权结果。|

日历模块的日程由 Agenda.kt 中的 Agenda.list / save / remove / refresh 管理。私有 agenda 存储标题、北京时间和已提醒状态。AgendaReceiver 接收下一次到期事件。使用 Clock、AlarmManager 和两个独立通知通道，分别显示下一条日程与到时提醒。通知点击跳到对应日期，锁屏可见性由 Options 和系统通知设置控制。

安卓桌面入口位于 Desktop.kt。ClockTile 用 TextClock 显示北京时间，点击进入钟面。CalendarTile 通过显式广播处理翻月、选日、回到今天和日程翻页，读取 CalendarData、Agenda 与 Options，按小组件 ID 在私有 calendar_tiles 中保存选中日期和页码，删除小组件时清理。日历不启动 Activity。设置页预览复用同一套 RemoteViews 和选日逻辑，预览选择不影响桌面。
