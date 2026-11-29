# Color Setp 0.3.6-alpha27 — 新页面启动配置衔接测试修复

在当前连接的OnePlus 5T / Android 17 / QQ 9.3.75中，用户于2026-10-30 19:36:38复现横屏工作区打开游戏信息后QQ退出。系统记录对应QPublicFragmentActivity启动后，配置从420dpi/sw411dp变为288dpi/sw600dp，触发SCREEN_LAYOUT、SCREEN_SIZE、SMALLEST_SCREEN_SIZE、DENSITY重建，随后QQ主进程以SIGKILL退出。用户对照普通全屏打开同一页面不会退出。没有普通异常堆栈，因此目前不能声称已经确认进程终止的完整调用链。

修复试验：在当前ROM已验证的ActivityTaskSupervisor.tryRealStartActivityInner原生启动事务创建前，仅对处于横屏工作区的受管Activity重新走正常父配置合并，使首次LaunchActivityItem能取得平板配置。没有修改QQ文件、清除QQ数据、伪造configChanges或禁止正常生命周期重建。保持alpha26的同向角色交换、圆角叠层、原生通知下拉和竖屏状态栏。

验证：新增真实生产钩子的启动前配置测试，连同已有切换夹具共26项通过；既有布局、旋转、交换、通知与退出回归通过。完整APK编译、v3签名及16KB对齐通过。D8仍有API37高于已知36的编译器提示。

已安装到当前连接手机，并于2026-10-30 19:50:52北京时间主动重启。用户已确认同一QQ游戏信息页面正常。19:53:04启动QPublicFragmentActivity，日志记录一次onCreate，未记录该页面的wm_relaunch；本次启动后未出现新的QQ主进程退出记录。该修复无QQ包名或设备应用列表白名单，对横屏工作区的受管全屏/副屏Activity通用，在原生启动事务生成前合并平板配置，因此未来安装的APP也进入同一路径。应用是否提供平板专用双栏资源仍由应用本身决定；不声称已验证所有第三方APP或所有ROM。此前7TP的alpha26验证不代替本手机的实测。历史ART系统框架随机崩溃不在本次修复结论内。

要求ARM64、Android API37、Root + LSPosed，作用域android/com.android.systemui/com.android.settings。保留LICENSE、THIRD_PARTY_NOTICES.md及原MiStep非商业同许可条款。对应源码随包，排除签名私钥、设备日志、用户截图和ROM反编译源码。
