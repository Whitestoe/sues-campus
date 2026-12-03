# SUES 校园通

**简体中文** | [English](README.md)

> **非官方项目。**本项目由独立开发者按个人学习、研究和自用目的开发与维护，
> 与上海工程技术大学及完美校园、新开普、学习通、U净、美的、奇安信等第三方
> 产品或服务不存在隶属、委托、授权或合作关系。项目按“现状”提供，不保证数据
> 实时性、完整性、准确性或持续可用性。开源许可证合规不等于学校或第三方服务
> 条款合规。本项目授予的权利以 GNU General Public License v3.0（GPL-3.0）为准。

> **AI 辅助开发声明。**本项目在需求分析、代码生成、重构、测试用例和文档编写
> 过程中使用了生成式 AI 工具。项目的功能取舍、账号与数据处理规则、构建发布
> 决定和实际设备验证由发布者负责。AI 输出可能存在错误、遗漏或安全风险，使用
> 前应审阅源码并自行验证。本声明不改变本项目采用的 GPL-3.0 许可证、第三方版权声明，
> 也不免除使用者遵守学校及第三方服务条款的责任。

## 平台支持

- Android：`1.1.1` 正式版，提供完整功能；
- iOS：`0.1.0`，已具备主体功能，但 Android `1.1.1` 的最新视觉重构、
  应用内背景/图标裁切和桌面 WidgetKit 组件尚未完全同步，也未进行真机验证。

iOS 免费签名和安装流程见
[docs/IOS_INSTALL_SIDESTORE.md](docs/IOS_INSTALL_SIDESTORE.md)。

## 下载

- [Android 最新正式版](https://github.com/Whitestoe/sues-campus/releases/tag/android-v1.1.1)
- [iOS 最新版本化未签名 IPA](https://github.com/Whitestoe/sues-campus/releases/tag/ios-v0.1.0)

iOS 安装包未签名，需要使用 SideStore 或 Xcode 自行签名。安装前请阅读
[iOS 安装说明](docs/IOS_INSTALL_SIDESTORE.md)。

## 共同功能

- 左侧可收起导航和可配置首页组件；
- 当前及未来课程表，支持按教学楼校准节次时间；
- 本学期成绩、GPA、学分和考试安排；
- 完美校园校园卡余额与本月交易；
- 学习通作业、考试和最近 7 天签到，任务列表显示持续更新的剩余时间；
- 双端提供每行三个图标的自定义网站快捷入口，支持名称、图片、名称首字占位、
  按条目选择 VPN，以及管理模式拖动排序和删除；
- U净洗衣、烘干、饮水只读记录与本月花费；
- 课程、考试和事项本地提醒；
- 本地缓存、手动刷新和数据清理；
- 按窗口宽度切换组件列数、首页组件高度和侧边栏形态。

首页学习通紧凑组件在“最近作业、进行中签到、最近考试”之间轮换，显示数字倒计时、
实际截止时间，并在事项到期后立即移出首页即时信息。

## Android 特有功能

- 校园快递测试功能：从符合规则的学校取件短信中提取货架号、地点和时间；
- 宿舍余电查询：通过无障碍服务操作官方完美校园缴费页；
- 奇安信 VPN 启动和无障碍辅助连接；
- 便捷入口内置完美校园、VPN、U净应用跳转；需要校园网的网站会先检测是否可
  直连，无法直连时再自动连接 VPN；
- 可选的“学习通新事项监听 · 测试”开关，默认关闭；
- 应用内检查 GitHub Release，汇总跨版本更新说明；APK 支持后台下载、通知栏进度、
  断点续传、固定镜像回退、SHA-256 校验和系统安装器更新；
- Android 桌面小组件。

学习通监听测试开启时，App 会尝试监听 `com.chaoxing.mobile` 的系统通知，以及包含
学习通关键词的短信，命中后触发一次后台只读同步。该功能需要短信权限和学习通通知
使用权，不保存通知或短信正文。学习通通知格式、短信来源、Cookie 和页面结构都可能
变化，因此该功能可能失败，且不会进行固定间隔轮询。

后台刷新会复用前台同步保存的课程路由和作业入口。首次升级或重新登录后，应先打开
学习通并完成一次前台同步；Cookie 失效、验证码或 anti-spider 验证仍需要用户介入。

## iOS 功能范围

- 与原 Android 版共享账户、教务、学习通、U净、便捷入口、首页模块和本地提醒；
- 可通过 GitHub Actions 生成未签名 IPA，并使用 SideStore 免费签名安装；
- 自定义网站会先检测校园教务入口是否可直连；要求 VPN 且无法直连时会提示先手动
  连接，iOS 不自动操作奇安信 VPN；
- 不包含校园快递、宿舍余电、无障碍自动化或 VPN 自动操作；
- 尚未实现 WidgetKit 桌面组件；
- Android 1.1.1 的六套主题重构和自定义图片/图标裁切页尚未完全同步，
  iOS 仍使用较早版本的外观实现；
- iOS 不允许第三方 App 读取其他 App 的通知或短信，因此没有学习通通知监听和
  Android 等价的即时后台触发；
- iOS 后台刷新受系统调度限制，不能保证实时更新。

## 数据与安全

- App 不运营开发者控制的业务后端；
- 教务账号和密码使用平台安全存储加密保存在本机；
- 校园卡、U净和学习通会话仅保存在本机；
- 课程、成绩、考试和交易记录缓存在本机，不上传到开发者服务器；
- 校园快递只保存解析后的取件元数据，不保存原始短信正文；
- 学习通监听测试不保存通知或短信正文；
- 完美校园通常只允许一个有效会话，第三方登录可能使官方 App 下线；
- 第三方接口变化时需要重新适配。

完整说明见 [PRIVACY.md](docs/PRIVACY.md) 和
[PRIVACY_EN.md](docs/PRIVACY_EN.md)。安全问题请按照
[SECURITY.md](SECURITY.md) 使用私密漏洞报告，不要公开提交账号、Cookie、token
或可复现的敏感数据。

## 构建

Android 需要 JDK 17+ 和 Android SDK Platform 36：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

APK 输出：

```text
app/build/outputs/apk/debug/app-debug.apk
```

iOS 需要 macOS + Xcode，或使用仓库中的 GitHub Actions：

```bash
cd ios
brew install xcodegen
xcodegen generate
xcodebuild \
  -project SUESCampus.xcodeproj \
  -scheme SUESCampus \
  -configuration Release \
  -sdk iphoneos \
  -destination "generic/platform=iOS" \
  -derivedDataPath build \
  CODE_SIGNING_ALLOWED=NO \
  CODE_SIGNING_REQUIRED=NO \
  build
```

## 开源许可

本项目采用 GNU General Public License v3.0（GPL-3.0）。SPDX 许可证标识为
`GPL-3.0-only`。完整文本见 [LICENSE](LICENSE) 和
[LICENSES/](LICENSES/)。分发修改版本或安装包时，应同时提供
对应完整源代码、构建方式、许可证文本和原有版权声明。第三方来源和依赖见
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 项目文档

- [更新日志](CHANGELOG.md)
- [Android 发布流程](docs/ANDROID_RELEASES.md)
- [iOS 发布流程](docs/IOS_RELEASES.md)
- [窗口适配说明](docs/ADAPTIVE_LAYOUT.md)
- [首页原子组件规范](docs/HOME_ATOMIC_WIDGET_SPEC.md)
- [隐私与数据处理](docs/PRIVACY.md)
- [安全策略](SECURITY.md)
- [参与贡献](CONTRIBUTING.md)

## 参考项目

- [HsxMark/MySUES](https://github.com/HsxMark/MySUES)：GPL-3.0，教务接口和业务设计；
- [sweetcornna/university-helper](https://github.com/sweetcornna/university-helper)：
  MIT，学习通只读接口和字段解析设计参考；
- [baijuqi/ujing-mini](https://github.com/baijuqi/ujing-mini)：MIT，U净请求字段参考；
- [Calvin-LL/Reorderable](https://github.com/Calvin-LL/Reorderable)：Apache-2.0，
  Compose 拖动排序组件。
