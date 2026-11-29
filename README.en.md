<p align="right"><a href="README.md">简体中文</a> · <strong>English</strong></p>

# ColorSetp for ColorOS 17

ColorSetp is an LSPosed module adapted for ColorOS 17. This repository contains the ColorSetp source tree only; it is not the MiStep repository or an official MiStep release.

| Item | Value |
| --- | --- |
| Package | `com.colorsetp` |
| Version | `1.0-April(27)` |
| Version code | `30034` |
| Runtime marker | `location-fix-20261111 coloros17` |
| Target | Android 17 / API 37, ARM64 |

## Source and attribution

This ColorOS port is derived from JIUSIS/MiStep 1.0.0 (base revision `32555b4`). It is an independent, non-official ColorSetp build. Original copyright, license, third-party notices, and upstream attribution are retained. No upstream MiStep repository history is included.

The project uses a custom noncommercial, share-alike source license. It is not an OSI-approved open-source license and does not grant commercial-use rights. Read [`LICENSE`](LICENSE), [`docs/许可说明.md`](docs/许可说明.md), and [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) before use or redistribution.

## Build and test

The source uses JDK 17, Android SDK platform 37, Android Build Tools 37.0.0, and Android NDK 28.2.13676358. See [`docs/构建说明.md`](docs/构建说明.md) for setup and build details.

Build an unsigned APK with:

```powershell
./build.ps1 -SdkPath <ANDROID_SDK> -JavaHome <JDK> -Unsigned
```

After building, run the offline test suite with:

```powershell
./test.ps1 -SdkPath <ANDROID_SDK> -JavaHome <JDK>
```

The repository does not include APKs, signatures, signing keys, device logs, or local SDK configuration. Device-specific behavior still requires validation on supported hardware; see [`VALIDATION.md`](VALIDATION.md).
