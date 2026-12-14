# ARCH Hytera Writer

海能达 PDC760 Android 写频助手公开源码，当前版本 `9.1.5-PDC760`。

## 功能

- 读取和写入 PDC760 区域、信道、联系人、接收组、扫描列表等配置。
- 支持新增区域和安全删除区域，删除区域不会删除其中的信道。
- 支持模拟信道完整参数、数字信道常用参数和整机 RCDB 备份/恢复。
- 写入前自动创建整机备份，写入完成后提示重启设备加载新配置。
- 支持在线升级和 Android 安全存储。
- 应用包名：`com.ham.pdcwriter.pdc760`
- versionCode：`59`
- 最低 Android：API 21

## 构建

需要 JDK 17、Android SDK 和 Gradle 8.x。

```powershell
$env:JAVA_HOME='C:\Program Files\Microsoft\jdk-17.0.20.101-hotspot'
$env:ANDROID_HOME='D:\CODEX\IC-705\toolchain\android-sdk'
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
gradle --no-daemon clean assembleRelease
```

正式签名通过本地开发环境完成，签名密钥不包含在仓库中。

## 发布包

- `releases/9.1.5/ARCH-Hytera-Assistant-9.1.5-PDC760.apk`
- `releases/9.1.5/ARCH-Hytera-Assistant-9.1.5-PDC760-aligned.apk`

## 安全边界

仓库排除了：

- 厂商 APK 的反编译分析目录
- 签名 keystore、密码和本机 SDK 配置
- 构建缓存、调试 XML、设备和测试备份
- 其他非源码二进制资料

写频操作有设备风险。写入前应保持供电稳定并保留完整备份。

## 许可

GNU GPL v3.0，详见 `LICENSE`。
