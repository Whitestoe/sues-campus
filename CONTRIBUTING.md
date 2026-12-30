# Contributing

[简体中文](#简体中文)

## English

Thank you for helping improve SUES Campus. This is an unofficial personal
project, so changes are reviewed on a best-effort basis.

### Before opening an issue

- Search existing issues first.
- Use the bug report form for reproducible problems.
- Use the feature request form for new ideas.
- Report security vulnerabilities through the private process in
  [SECURITY.md](SECURITY.md), not through a public issue.

### Code changes

1. Keep changes focused on one problem.
2. Follow the existing Kotlin, Jetpack Compose, and SwiftUI style.
3. Update tests and documentation when behavior changes.
4. Every formal Chinese document under `docs/` must have a matching `_EN.md`
   version with reciprocal language links; update both versions and the
   [documentation index](docs/README_EN.md) together.
5. Reuse the academic interfaces and parsing patterns documented in
   [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md); do not copy unrelated code.
6. Preserve upstream copyright, license, and attribution notices.
7. State whether generative AI materially assisted the change.
8. Do not publish internal research, handoff notes, private screenshots, or
   implementation-planning documents.
9. Commit with your own GitHub-linked name and email, never an agent or shared
   placeholder identity. For example:

   ```sh
   git config user.name "Your Name"
   git config user.email "<ID+username@users.noreply.github.com>"
   ```

### Privacy and test data

Never submit or attach:

- usernames, passwords, student IDs, phone numbers, or room identifiers;
- active cookies, tokens, QR login URLs, or signing credentials;
- raw SMS or notification bodies containing personal information;
- APKs, IPAs, keystores, provisioning profiles, or generated build directories.

Use your own test account and redact screenshots with opaque blocks.

### Build checks

Run the relevant checks before submitting:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Release-signed test APK (must use the same signing certificate as the installed release):

```powershell
.\tools\build.ps1 -ReleaseSigned
```

The four `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`
and `ANDROID_KEY_PASSWORD` environment variables must be set; never commit them.

For iOS, ensure the GitHub Actions workflow or a local Xcode build succeeds.

### Licensing

By contributing, you agree that your contribution may be distributed under
GPL-3.0-only. Do not contribute code that cannot be combined with this project's
license and the notices in [LICENSES/](LICENSES/).

## 简体中文

欢迎参与 SUES 校园通。本项目为非官方个人项目，维护者会尽力处理问题和 PR。

提交问题前请先搜索已有 Issue。功能故障使用 Bug 模板，新功能使用建议模板；
安全漏洞必须通过 [SECURITY.md](SECURITY.md) 中的 GitHub 私密报告提交。

代码修改应满足：

- 一次修改只解决一个明确问题；
- 遵循现有 Kotlin、Compose 和 SwiftUI 风格；
- 行为发生变化时同步更新测试和文档；
- `docs/` 下的正式中文文档必须提供对应的 `_EN.md` 英文版本，添加双向语言链接，
  并同步更新[文档索引](docs/README.md)；
- 保留上游版权、许可证和来源声明；
- 不公开内部调研、交接记录、私人截图或实现规划文档；
- 不提交账号、密码、学号、手机号、寝室、Cookie、token、短信正文、签名密钥、
  APK/IPA 或构建目录；
- 使用本人测试账号，截图中的个人信息必须使用不可还原的色块遮挡；
- 如生成式 AI 对修改有实质帮助，请主动说明。
- 提交时必须使用与本人 GitHub 账号关联的姓名和邮箱，不得使用 AI 代理或占位身份；
  可在仓库内执行 `git config user.name`、`git config user.email` 设置，示例见英文
  章节。

提交内容视为同意按 `GPL-3.0-only` 分发，并确认其可以与
[LICENSES/](LICENSES/) 中的许可证兼容。
