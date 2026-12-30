# SUES 校园通

**简体中文** | [English](README.md)

[![Android 版本][android-badge]][android-release]
[![iOS 构建][ios-badge]][ios-release]
[![许可证][license-badge]][license]
[![平台][platform-badge]][docs]

面向上海工程技术大学的非官方双端校园助手，集中提供课表、成绩、考试、
校园卡消费、学习通事项、U净记录、提醒和可自定义首页卡片。应用以本机存储为
基础，不依赖开发者业务后端。

[下载](#下载) • [文档][docs] • [iOS 安装][ios-install] •
[更新日志][changelog] • [参与贡献][contributing] • [安全策略][security]

> [!WARNING]
> 本项目与学校及所连接的第三方服务无隶属或授权关系，按“现状”提供。开源许可证
> 合规不能替代学校或第三方服务条款。项目开发使用生成式 AI，发布者仍负责功能
> 取舍、数据处理和设备验证。

## 平台支持

| 平台 | 状态 | 要求 |
| --- | --- | --- |
| Android | `1.3.1` 正式版 | Android 8.0+（API 26） |
| iOS / iPadOS | `0.5.1` 测试版 | iOS 17+；LiveContainer + SideStore 或 Xcode 签名 |

iOS 在完成真机验证前继续标记为测试版。当前免费签名分发无法保证 App Group
entitlement，因此暂不提供 WidgetKit 组件。

## 下载

| 平台 | 安装包 | 安装方式 |
| --- | --- | --- |
| Android | [APK][android-release] | 安装签名 APK，并确认系统安装提示 |
| iOS | [未签名 IPA][ios-release] | 按 [LiveContainer + SideStore 教程][ios-install]操作 |

Android 包使用项目固定发布密钥签名。iOS 包必须由用户自己的 Apple ID 在设备端
签名；不要共享 Apple ID、密码、验证码或 Provisioning Profile。

## 功能

| 模块 | 提供内容 |
| --- | --- |
| 教务 | 默认本周课表、全学期视图、重叠并排、成绩、GPA 和考试安排 |
| 学习通 | 作业、考试、近 7 天签到、截止时间和倒计时 |
| 校园卡 | 余额与本月交易分类 |
| U净 | 洗衣、烘干、饮水记录和本月花费 |
| 首页 | 可排序即时信息卡片、六套主题、图片背景和玻璃控制 |
| 便捷入口 | 每行三个快捷入口，支持名称、图标、排序和 VPN 标记 |
| 提醒 | 课程、考试、学习通事项和 U净订单本地通知 |
| 数据 | 本地缓存、各页面独立刷新和本地数据清理 |
| 语言 | 简体中文与 English：Android 支持应用内即时切换并持久保存；iOS 跟随系统语言 |

Android 额外支持校园快递、宿舍余电、辅助 VPN 和应用内 APK 更新。

## 快速开始

1. 安装 Android APK，或按 iOS 安装教程完成首次配置；
2. 在“账户”中仅登录需要使用服务；
3. 缓存过期后在对应页面下拉刷新；
4. 在“工具箱”配置外观与语言、提醒、权限、导航、测试功能和更新。

## 技术栈

| 层 | 技术 |
| --- | --- |
| Android | Kotlin、Jetpack Compose、WorkManager、WebView 和本地 JSON 缓存 |
| iOS | SwiftUI、WebKit、Keychain、UIKit 图片处理和 GitHub Actions |
| 后端 | 无开发者业务后端；请求直接发送给用户选择的服务 |

## 构建与测试

Android 需要 JDK 17+ 和 Android SDK Platform 36：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

需要生成可覆盖正式版安装的测试包时，先设置 `ANDROID_KEYSTORE_PATH`、
`ANDROID_KEYSTORE_PASSWORD`、`ANDROID_KEY_ALIAS` 和 `ANDROID_KEY_PASSWORD`，再执行：

```powershell
.\tools\build.ps1 -ReleaseSigned
```

iOS 构建需要 macOS/Xcode 或仓库中的 GitHub Actions，详见
[iOS 发布规范][ios-releases]。

## 隐私与安全

- 账号凭据保存在 Android Keystore 或 iOS Keychain；
- Cookie 和会话由系统 WebView/WebKit 管理；
- 校园数据和交易记录只保存在本机，不上传到开发者业务后端；
- 完美校园通常只允许一个有效会话，第三方登录可能使官方 App 下线；
- 请勿公开账号、Cookie、token、寝室或短信内容。

使用前请阅读[隐私说明][privacy]和[安全策略][security]。

## 参与贡献

欢迎提交问题和范围明确的 Pull Request。修改代码或文档前请阅读
[CONTRIBUTING.md][contributing]。安全问题必须按 [SECURITY.md][security]
使用 GitHub 私密漏洞报告。

## 许可证

项目采用 GNU GPL v3.0，SPDX 标识为 `GPL-3.0-only`。详见
[LICENSE][license]、[LICENSES/](LICENSES/) 和
[THIRD_PARTY_NOTICES.md][third-party]。

## 致谢

- [HsxMark/MySUES](https://github.com/HsxMark/MySUES)，GPL-3.0：
  教务接口调研以及课程、成绩和考试逻辑；
- [sweetcornna/university-helper](https://github.com/sweetcornna/university-helper)，
  MIT：学习通登录隔离和只读解析参考；
- [baijuqi/ujing-mini](https://github.com/baijuqi/ujing-mini)，MIT：
  U净请求字段和订单解析参考；
- [Calvin-LL/Reorderable](https://github.com/Calvin-LL/Reorderable)，
  Apache-2.0：Android 拖动排序；

界面布局与交互也参考了 [Now in Android](https://github.com/android/nowinandroid)、
[Compose Samples](https://github.com/android/compose-samples)、
[IceCubesApp](https://github.com/Dimillian/IceCubesApp)、
[DockDoor](https://github.com/ejbills/DockDoor) 和
[CodeEdit](https://github.com/CodeEditApp/CodeEdit) 的设计模式。未复制这些项目的
源代码，详情见[第三方来源][third-party]。

精确上游提交、依赖版本和版权声明见[第三方来源][third-party]。

[docs]: docs/README.md
[ios-install]: docs/IOS_INSTALL_SIDESTORE.md
[ios-releases]: docs/IOS_RELEASES.md
[privacy]: docs/PRIVACY.md
[security]: SECURITY.md
[contributing]: CONTRIBUTING.md
[changelog]: CHANGELOG.md
[third-party]: THIRD_PARTY_NOTICES.md
[license]: LICENSE
[android-release]: https://github.com/Whitestoe/sues-campus/releases/tag/android-v1.3.1
[ios-release]: https://github.com/Whitestoe/sues-campus/releases/tag/ios-v0.5.1
[android-badge]: https://img.shields.io/badge/Android-1.3.1-3DDC84?logo=android&logoColor=white
[ios-badge]: https://img.shields.io/badge/iOS-0.5.1%20test-000000?logo=apple&logoColor=white
[license-badge]: https://img.shields.io/badge/license-GPL--3.0--only-blue
[platform-badge]: https://img.shields.io/badge/platform-Android%20%7C%20iOS-4C8BF5
