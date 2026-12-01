# Android 发布与自动更新

Android App 最多每 24 小时读取一次 GitHub Releases，只接受以下格式的正式版本：

```text
Tag:   android-v<versionName>
Asset: SUES-Campus-<versionName>.apk
```

Release 必须由 GitHub 为 APK 生成 `sha256` digest。App 下载后会在本机重新计算
SHA-256，校验成功后通过 `FileProvider` 打开 Android 系统安装器。安装过程始终需要
用户确认，并且 Android 会拒绝与当前 App 签名不一致的更新包。

下载任务由 WorkManager 执行并显示进度通知。关闭更新对话框或退到后台不会取消
下载；需要停止时应在通知或更新对话框中使用“取消下载”。

## 发布步骤

1. 在 `app/build.gradle.kts` 同时提高 `versionCode` 和 `versionName`。
2. 提交代码并推送 `main`。
3. 创建与 `versionName` 一致的标签：

   ```bash
   git tag android-v0.28.16
   git push origin android-v0.28.16
   ```

4. `android-release.yml` 会构建签名 APK、运行测试和 lint、验证签名，并在
   GitHub Releases 创建正式版本。

## GitHub Actions Secrets

以下值只存放在 GitHub Actions Secrets，不得提交到仓库：

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

长期更新必须持续使用同一个签名密钥。丢失密钥后，已安装版本只能卸载后重新安装。
