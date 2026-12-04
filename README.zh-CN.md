# SUES 校园通

**简体中文** | [English](README.md)

SUES 校园通是一个面向上海工程技术大学的非官方个人项目，用于集中查询课程、成绩、考试、校园卡、学习通和 U净等信息。

> **声明：**本项目与学校及完美校园、新开普、学习通、U净、奇安信等第三方服务无隶属或授权关系，按“现状”提供。项目在开发中使用生成式 AI，发布者负责功能取舍、数据处理和实际设备验证。开源许可证合规不等于第三方服务条款合规。

## 版本

- **Android：**`1.1.2` 正式版。
- **iOS：**`0.1.0` 测试版。源码已同步本次外观与交互重构，未签名 IPA
  已通过 GitHub Actions 构建；仍待真机验证。

## 下载

- [Android 最新版](https://github.com/Whitestoe/sues-campus/releases/tag/android-v1.1.2)
- [iOS 未签名 IPA](https://github.com/Whitestoe/sues-campus/releases/tag/ios-v0.1.0)

iOS 推荐使用官方 LiveContainer + SideStore 组合包，详见
[iOS 安装说明](docs/IOS_INSTALL_SIDESTORE.md)中的官方下载入口和 Agent 协助流程。

## 快速开始

1. 安装 Android APK 或已签名的 iOS IPA；
2. 在“账户”页面登录需要的服务，账号和会话只保存在本机；
3. 首次登录或缓存过期后，在对应页面单独下拉刷新；
4. 在“工具箱”配置首页布局、主题、权限、提醒和测试功能。

## 功能

| 模块 | 已实现内容 |
|---|---|
| 教务 | 默认本周课表、重叠课程轮换、全学期视图、成绩、GPA、学分和考试安排 |
| 学习通 | 作业、考试、近 7 天签到和倒计时 |
| 校园卡 | 余额与本月交易分类 |
| U净 | 洗衣、烘干、饮水记录及本月花费 |
| 首页 | 可增删、拖动和调整顺序的组件，六套主题，图片背景与组件玻璃 |
| 便捷入口 | 每行三个网站入口，支持自定义名称、图标、排序和 VPN 标记 |
| 提醒 | 课程、考试、学习通事项和 U净订单本地通知 |
| 数据 | 本地缓存、手动刷新和本地数据清理 |

Android 额外提供校园快递、宿舍余电、VPN 自动化、系统更新和桌面小组件。iOS 受系统能力及免费签名限制，不提供跨 App 自动化、短信或通知监听、VPN 自动操作和 WidgetKit 桌面组件。

## 技术栈

- **Android：**Kotlin、Jetpack Compose、WorkManager、WebView 和本地缓存；
- **iOS：**SwiftUI、WebKit、Keychain 会话和 GitHub Actions 未签名 IPA 构建；
- **后端：**无开发者业务后端，请求直接发送给用户选择的学校或第三方服务。

## 构建

Android 需要 JDK 17+ 和 Android SDK Platform 36：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

iOS 需要 macOS + Xcode，或使用仓库中的 GitHub Actions。具体步骤见 [iOS 发布流程](docs/IOS_RELEASES.md)。

## 数据与安全

- App 不运营开发者控制的业务后端；
- 账号和密码使用平台安全存储保存在本机；
- Cookie、会话、课程、成绩和交易缓存不会上传到开发者服务器；
- 完美校园通常只允许一个有效会话，第三方登录可能使官方 App 下线；
- 请勿公开提交账号、Cookie、token、寝室或短信内容。

完整说明见 [隐私说明](docs/PRIVACY.md) 和 [安全策略](SECURITY.md)。

## 许可证

本项目采用 GNU General Public License v3.0，SPDX 标识为
`GPL-3.0-only`。完整文本见 [LICENSE](LICENSE) 和 [LICENSES/](LICENSES/)。
第三方来源见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 文档

- [文档索引](docs/README.md)
- [更新日志](CHANGELOG.md)
- [参与贡献](CONTRIBUTING.md)
- [Android 发布流程](docs/ANDROID_RELEASES.md)
- [iOS 发布流程](docs/IOS_RELEASES.md)
- [iOS 安装说明](docs/IOS_INSTALL_SIDESTORE.md)
- [隐私说明](docs/PRIVACY.md)
- [安全策略](SECURITY.md)
- [行为准则](CODE_OF_CONDUCT.md)

## 参考项目

项目在接口调研和开源实现基础上完成，感谢以下项目：

- [HsxMark/MySUES](https://github.com/HsxMark/MySUES)，GPL-3.0：
  教务接口调研，以及课程、成绩和考试业务逻辑；
- [sweetcornna/university-helper](https://github.com/sweetcornna/university-helper)，
  MIT：学习通登录隔离和只读任务解析参考；
- [baijuqi/ujing-mini](https://github.com/baijuqi/ujing-mini)，MIT：
  U净请求字段、订单数据和只读解析参考；
- [Calvin-LL/Reorderable](https://github.com/Calvin-LL/Reorderable)，
  Apache-2.0：Android 拖动排序依赖；
- [CanHub/Android-Image-Cropper](https://github.com/CanHub/Android-Image-Cropper)，
  Apache-2.0：Android 背景图片裁切流程。

iOS 端为原生 Swift 实现，不嵌入 MySUES Flutter 运行时，也不链接 Android
专用拖动排序库。上游精确提交、版权声明和依赖版本见
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
