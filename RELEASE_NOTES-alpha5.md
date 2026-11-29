# Color Setp 0.3.4-alpha5 — ColorOS 17 实验移植

基于 JIUSIS/MiStep，提交 32555b4b7864edf4d7476092a6057bdf97199383，非官方发行。上游：https://github.com/JIUSIS/MiStep 。保留 LICENSE、THIRD_PARTY_NOTICES.md 和上游文档；上游测试声明不等于本移植的验证结果。仅 One Step，无 BigBang。图标为 Color Setp 重新绘制。

## 当前交互

- 竖屏缩小顶部，主副窗口提高到约屏幕高度的 18% 处。副区独立横纵缩放填满，窗口间无额外缝隙。
- 横屏顶部功能与背景完全隐藏，不保留高度。三个副屏固定左侧，主区在右侧；主任务按原比例放大到右侧区域内的最大尺寸，不遮挡副屏，可能有上下留边。支持反向横屏；回到竖屏恢复顶部。遵循系统自动旋转/旋转锁定设置。
- 屏幕上角向内斜滑进入；横屏可用右上角斜滑退出。副屏按住约 320ms，再滑动到主区或另一个副区交换，不显示蓝色边框。横屏交换任务后副屏列仍在左侧。
- 标题双击或退出按钮返回全屏桌面；普通 Home 保留工作区。开机自启默认关闭，启用后首次解锁进入。
- 音乐媒体、应用栏、付款码与乘车码已移除，VPN 保留。
- 亮度左、音量右，使用原生控制器联动手机数值。开关卡片采用与音量条相同的浅灰底，顶部使用模糊壁纸。
- 最近应用使用全屏遮罩弹窗，外部点击关闭并消费该次触摸。
- 剪贴板面板外点击自动收起，面板内操作保留；旋转、退出或锁屏时关闭。
- VPN 弹窗支持自选提供 VPN 服务或 QS 磁贴的应用；只有应用提供且已加入系统快捷设置的磁贴才可直接切换。无开关接口时明确提示，不模拟连接，也不自动连接任意 VPN。

斜滑短行程、移动中触发参考 SangLuoCN/OneStep4 的交互思路，识别器在本工程独立实现，未复制其源文件。

## 构建与加载

Windows PowerShell、JDK 21、Android SDK platform android-37.0、build-tools 37.0.0、NDK 28.2.13676358。

```powershell
./build.ps1 -SdkPath C:/Android/sdk -JavaHome C:/Java/jdk-21 -Unsigned
./test.ps1 -SdkPath C:/Android/sdk -JavaHome C:/Java/jdk-21 -Python python
```

输出在 dist，自行签名，私钥不分发。D8 提示最高支持 API 36。离线模拟 WMS/SurfaceControl 测试不能替代真机渲染、输入与传感器验证。实际实测另见 VALIDATION.md。

包名 dev.colorsetp.mistep。LSPosed 作用域 android、com.android.systemui、com.android.settings。本次修改系统框架旋转策略，覆盖安装后需要重启。主屏使用 MagnificationSpec 等比缩放，副屏使用独立 X/Y SurfaceControl 矩阵。未知 native input 二进制仍拒绝 hook，不伪造兼容白名单。

## 重启排查

2026-10-29 21:49:20 意外系统框架重启已确认：内核启动 ID 未变，system_server 使用统计线程在 libart.so String::ToModifiedUtf8()+20 中 SIGSEGV，栈涉及应用使用记录查询。栈上无直接 Color Setp 调用，尚不能认定根因或排除模块/LSPosed 间接影响。本版不声称修复该崩溃，未清除用户使用统计数据。

## 许可

沿用上游 LicenseRef-MiStep-NC-SA-1.0（非商用、自定义共享源码许可，非 OSI 开源许可）。完整对应源码、原许可和第三方声明随衍生发行保留；再分发还须满足 LICENSE 公开源码及署名要求。未代用户公开发布代码。
