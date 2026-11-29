# 历史记录：Color Setp 0.3.0-alpha1

此文件仅记录 alpha1；当前布局以 RELEASE_NOTES-alpha7.md 为准，构建环境见 RELEASE_NOTES-alpha5.md。旧版音乐、应用栏及横滑说明已失效。

这是基于 JIUSIS/MiStep 的衍生移植，不是 MiStep 官方发行，也不是完全独立重写的程序。上游版本：32555b4b7864edf4d7476092a6057bdf97199383（https://github.com/JIUSIS/MiStep）。保留 LICENSE、THIRD_PARTY_NOTICES.md 与上游文档；上游功能说明、测试结果不代表本移植已验证。

只实现 One Step 方向，无 BigBang。图标为本次重新绘制的原创矢量：深蓝渐变、白色主窗口、薄荷绿三格侧栏；已替换两个 PNG 密度资源并增加自适应/单色图标。图标源文件见 docs/colorsetp-icon.svg 与 module/src/main/res/drawable。

## 本次改动

- 独立包名 dev.colorsetp.mistep，独立状态文件/设置键；限 Android API 37 且 ColorOS 17 标识匹配时安装 hooks。
- 保留 MiStep 主任务缩放、TaskView 副任务、窗口交换与退出恢复框架。
- 增加 ColorOS 桌面识别；修复混合 Binder 参数的字符串转换；适配实机 QSHostAdapter 和 FlashlightControllerImpl。
- 用普通 Android 控件替代小米控制中心插件依赖，用 MediaSessionManager 替代小米音乐卡片实现。
- 停用部分小米专用自由窗/灵动岛 hooks。未知 native input 二进制仍拒绝安装 native hook，不伪造兼容白名单。

## 构建与验证

Windows PowerShell；JDK 21，Android SDK platform android-37.0、build-tools 37.0.0、NDK 28.2.13676358。通过 Android SDK Manager 获取 SDK/NDK；libs 中包含构建用 Xposed API 与对应许可。

```powershell
./build.ps1 -SdkPath C:/Android/sdk -JavaHome C:/Java/jdk-21 -Unsigned
./test.ps1 -SdkPath C:/Android/sdk -JavaHome C:/Java/jdk-21 -Python python
```

产物在 dist；自行用 apksigner 签名，私钥不随源码分发。构建已通过，SDK 自带 D8 提示最高支持 API 36，但输出 DEX 与 APK 成功，实机可安装。已通过全部离线测试、签名检查、16KB zipalign；native 独立进程自测 1301 项通过（不安装系统 hook）。图标资源更新后重新构建与签名验证通过。

## 实机结果与限制（2026-10-29）

OnePlus 5T / ColorOS V17.0.0 / Android 17 API 37 / LSPosed 2.1.0：模块已安装并加载到 system_server、SystemUI；已获取 TaskViewFactory、ShellExecutor、TaskViewTransitions。实测工作区显示，当前应用缩至约 0.747 倍，顶部工具区和右侧三个空格显示；退出/挂起后缩放恢复到 1。

尚未完成：副任务收纳与主副交换的完整实机验证、横屏与触摸、全部快捷开关。亮度控件目前存在 ROM 亮度范围读取失败。不能据此宣称 ColorOS 17 全功能兼容。

在 LSPosed 中启用 Color Setp，作用域 android / com.android.systemui / com.android.settings，重启。竖屏从左上角向右或右上角向左横滑进入；空格“+”收纳主应用，已有格用于交换。异常时停用本模块并重启。此前独立浮层原型 dev.colorsetp.app 已禁用，避免两个版本混淆。

源码随安装包完整归档为 ColorSetp-MiStep-source.zip。本移植沿用上游 LicenseRef-MiStep-NC-SA-1.0；再分发须遵循所附 LICENSE 的全部要求，包括公开对应源码及署名要求。
