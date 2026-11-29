<p align="right"><strong>简体中文</strong> · <a href="README.en.md">English</a></p>

# ColorSetp for ColorOS 17

ColorSetp 是面向 ColorOS 17 的 LSPosed 模块。本仓库只收录 ColorSetp 移植工程及构建、测试所需文件，不包含 MiStep 上游仓库历史，也不是 MiStep 官方发行版。

| 项目 | 信息 |
| --- | --- |
| 包名 | `com.colorsetp` |
| 版本 | `1.0-April(27)` |
| 版本码 | `30034` |
| Runtime marker | `location-fix-20261111 coloros17` |
| 目标平台 | Android 17 / API 37、ARM64 |

## 来源与署名

此 ColorOS 移植版基于 JIUSIS/MiStep 1.0.0（基线修订 `32555b4`）开发，是独立的非官方 ColorSetp 版本。原有版权、许可证、第三方声明及上游来源说明均予以保留。

项目使用自定义的非商用、相同方式共享源码许可；它不是 OSI 批准的开源许可证，也不授予商业使用权。使用或再分发前请阅读 [`LICENSE`](LICENSE)、[`docs/许可说明.md`](docs/许可说明.md) 和 [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)。

## 构建与测试

需要 JDK 17、Android SDK Platform 37、Android Build Tools 37.0.0 和 Android NDK 28.2.13676358。环境配置见 [`docs/构建说明.md`](docs/构建说明.md)。

构建未签名 APK：

```powershell
./build.ps1 -SdkPath <ANDROID_SDK> -JavaHome <JDK> -Unsigned
```

构建完成后运行离线测试：

```powershell
./test.ps1 -SdkPath <ANDROID_SDK> -JavaHome <JDK>
```

仓库不包含 APK、签名文件、签名密钥、设备日志或本机 SDK 配置。设备适配仍需在目标硬件上验证，详见 [`VALIDATION.md`](VALIDATION.md)。
