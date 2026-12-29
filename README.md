# 净讯（Jingxun）

零联网、轻量级 Android 本地通知降噪与关键信息提取工具，采用 Google Material Design 3 界面风格。

手机一天弹几十上百条通知，很多 App 把促销活动和验证码、取件码、扣款提醒混在同一个通知渠道里。**净讯**不联网、不上传云端，只在设备端把关键信息挑出来集中放一屏，其余营销与低优先级通知静默计数。

## 核心特点

- **只留关键**：自动提取 **验证码**、**快递取件码**、**扣款与订阅**、**出行与日程**，验证码和取件码支持一键复制。
- **开箱即用**：内置 `均衡 / 极简 / 扣款 / 专注` 四套规则模板，一键切换提取开关与忽略词，无需逐个 App 折腾通知渠道。
- **彻底离线**：未申请 `INTERNET` 与 `ACCESS_NETWORK_STATE` 权限，禁用系统云备份（`allowBackup="false"`），数据仅存本机 SQLite。
- **轻量原生**：Kotlin + Jetpack Compose + Material 3（动态取色），纯矢量自适应图标（支持 Android 13+ 单色主题）。

## 界面预览

| 今天 | 规则 |
| :---: | :---: |
| <img src="docs/inbox.png" width="260" alt="今天页" /> | <img src="docs/rules.png" width="260" alt="规则页" /> |

## 构建与测试

环境要求：JDK 21、Android SDK Platform 36、Build-Tools 36.0.0。

```bash
# 运行单元测试
./gradlew testDebugUnitTest

# 构建 Debug APK
./gradlew assembleDebug

# 构建 Release APK（已开启 R8 与资源裁剪）
./gradlew assembleRelease -x lintVitalRelease
```

## 权限与隐私说明

仅使用 Android 系统标准的 `BIND_NOTIFICATION_LISTENER_SERVICE`（需用户在系统「通知使用权」页面手动开启）。所有通知解析、去重与存储均在设备本地完成，无任何网络请求。

## 版本

当前版本：`2026.12.29`
