# 第三方来源、依赖与许可证

本项目按 GNU General Public License v3.0（GPL-3.0，SPDX：`GPL-3.0-only`）
发布，完整文本见 [LICENSE](LICENSE)。本文件汇总主要参考项目、直接依赖和已知
许可证，不构成法律意见。

## 参考或改编项目

| 项目 | 用途 | 已知许可证 |
| --- | --- | --- |
| [HsxMark/MySUES](https://github.com/HsxMark/MySUES) | 教务接口、数据结构、成绩、课程和考试业务设计参考；部分逻辑移植或改编为 Kotlin | GPL-3.0 |
| [sweetcornna/university-helper](https://github.com/sweetcornna/university-helper) | 学习通登录隔离、只读接口和字段解析设计参考 | MIT |
| [baijuqi/ujing-mini](https://github.com/baijuqi/ujing-mini) | U净请求头和订单字段行为参考 | MIT |

本项目未直接嵌入上述项目的 Flutter 页面、桌面运行时、蓝牙控制、支付或设备控制
代码。从 GPL-3.0 项目移植或改编的内容继续受 GPL-3.0 约束，并保留原项目及贡献者
的版权归属。

## 直接运行时依赖

| 组件 | 用途 | 已知许可证 |
| --- | --- | --- |
| [AndroidX Core](https://developer.android.com/jetpack/androidx) | Android 基础兼容组件 | Apache-2.0 |
| [AndroidX Activity Compose](https://developer.android.com/jetpack/androidx/releases/activity) | Compose Activity 集成 | Apache-2.0 |
| [AndroidX Lifecycle ViewModel Compose](https://developer.android.com/jetpack/androidx/releases/lifecycle) | 状态与 ViewModel 集成 | Apache-2.0 |
| [Jetpack Compose](https://developer.android.com/compose) | Android 界面 | Apache-2.0 |
| [Material 3](https://m3.material.io/) | Material Design 组件 | Apache-2.0 |
| [OkHttp](https://square.github.io/okhttp/) | HTTP 客户端 | Apache-2.0 |
| [Calvin-LL/Reorderable](https://github.com/Calvin-LL/Reorderable) | Compose 拖动排序 | Apache-2.0 |

## 使用说明

各依赖的具体版本定义在 `app/build.gradle.kts`。如果分发该项目的修改版本或 APK，
应同时遵守本项目及这些依赖的许可证、版权声明和 NOTICE 文件要求。第三方服务、
接口和商标仍归其各自权利人所有。
