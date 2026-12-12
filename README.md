# 闹钟（Android）

一个零第三方依赖的安卓闹钟应用，纯 Java + Android 系统 API，清霜柔透配色。
包名 `com.chak.alarm`，minSdk 26（Android 8.0+），targetSdk 34。

## 功能

- 添加 / 编辑 / 删除多个闹钟，开关启用停用
- 标签、重复规则：只响一次 / 每天 / 工作日 / 周末 / 自定义星期
- 响铃全屏界面（锁屏弹出）：系统闹钟铃声循环播放 + 可选震动
- 「关闭闹钟」和「稍后提醒 5 分钟」，无人操作 10 分钟自动停止
- 一次性闹钟响过自动关闭；重复闹钟自动注册下一次
- 开机、改系统时间/时区后自动恢复已开启的闹钟
- 主界面显示下一个闹钟时间

## 关键实现

- 用 `AlarmManager.setAlarmClock()` 注册闹钟：准时、不被省电策略延迟，
  且按系统规则**不需要** `SCHEDULE_EXACT_ALARM` 权限。
- 响铃靠高优先级通知的 `fullScreenIntent` 拉起 `RingingActivity`
  （`showWhenLocked` + `turnScreenOn`），铃声走 `USAGE_ALARM` 音频通道，
  静音模式下也能响（取决于系统闹钟音量）。
- 闹钟数据以 JSON 存在 SharedPreferences，无数据库。

## 权限说明

| 权限 | 用途 |
|---|---|
| `POST_NOTIFICATIONS` | 响铃通知（Android 13+ 首次打开时申请） |
| `USE_FULL_SCREEN_INTENT` | 锁屏全屏响铃（Android 14+ 需在设置中允许，应用内有引导） |
| `VIBRATE` | 响铃震动 |
| `WAKE_LOCK` | 响铃时保持 CPU 唤醒 |
| `RECEIVE_BOOT_COMPLETED` | 开机恢复闹钟 |

另外国产系统（小米/华为等）可能需要在系统设置里给本应用开「自启动」和
「后台弹出界面」，否则锁屏响铃可能被拦。应用内的全屏通知提示条会引导到对应设置。

## 用 Android Studio 打开

1. Android Studio → Open → 选择本项目根目录
2. 等 Gradle 同步完成（首次需要联网下载 Gradle 8.7 和 Android Gradle Plugin 8.5.2）
3. 连接手机或开模拟器，点 Run

> 注：本仓库未包含二进制文件 `gradle/wrapper/gradle-wrapper.jar`。
> 用 Android Studio 打开时会自动生成；命令行可先运行
> `gradle wrapper --gradle-version 8.7` 生成，再用 `./gradlew`。
> （如果 `./gradlew` 没有执行权限，先 `chmod +x gradlew`。）

命令行打包（需要 JDK 17 + Android SDK，`local.properties` 里写 `sdk.dir=...`）：

```bash
./gradlew assembleDebug
# APK 输出在 app/build/outputs/apk/debug/app-debug.apk
```

## 项目结构

```
app/src/main/java/com/chak/alarm/
├── MainActivity.java       主界面：闹钟列表
├── EditAlarmActivity.java  添加/编辑闹钟
├── RingingActivity.java    响铃界面（铃声+震动+稍后提醒）
├── AlarmReceiver.java      闹钟到点回调：发全屏通知、注册下一次
├── BootReceiver.java       开机/改时间后恢复闹钟
├── AlarmScheduler.java     向系统注册/取消闹钟
├── AlarmStore.java         本地存储（SharedPreferences + JSON）
└── AlarmItem.java          闹钟数据模型 + 下一次响铃时间计算
app/src/main/res/
├── layout/                 界面布局
└── drawable/               清霜柔透背景、卡片、按钮、图标
```

## 开源协议

[MIT License](LICENSE)
