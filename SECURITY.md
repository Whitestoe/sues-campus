# 安全策略 / Security Policy

## 支持范围 / Supported versions

本项目为非官方个人项目，仅为最新版和 `main` 分支提供尽力而为的安全处理，不承诺
旧版本维护、修复时限或长期支持。

This is an unofficial personal project. Security fixes are handled on a
best-effort basis for the latest release and the `main` branch only. Older
versions, backports, response deadlines, and long-term support are not
guaranteed.

## 报告安全问题 / Reporting a vulnerability

请通过仓库的 **Security → Report a vulnerability** 使用 GitHub 私密漏洞报告，
不要使用公开 Issue、Discussion、Pull Request 或提交记录披露安全问题。

Use the repository's **Security → Report a vulnerability** flow for GitHub
private vulnerability reporting. Do not disclose security issues through public
issues, discussions, pull requests, or commit history.

报告中请说明受影响版本、影响范围、复现条件和建议修复方式。请只提供验证问题所
必需的信息，并移除真实账号、密码、学号、手机号、Cookie、token、寝室、短信正文
和其他个人数据。

Include the affected version, impact, reproduction conditions, and suggested
mitigation. Provide only the information needed to verify the issue and redact
real credentials, student IDs, phone numbers, cookies, tokens, room identifiers,
SMS bodies, and other personal data.

## 安全范围 / Scope

本策略重点关注：

- 登录凭据、Cookie、token 或会话的意外泄露；
- 本地加密存储、数据清理和备份逻辑缺陷；
- 任意文件、命令或页面注入；
- 绕过身份验证或权限边界的缺陷；
- 测试数据、日志或构建产物意外包含个人信息。

This policy focuses on:

- Accidental disclosure of credentials, cookies, tokens, or sessions;
- Defects in encrypted local storage, data deletion, or backup handling;
- Arbitrary file, command, or page injection;
- Authentication or authorization boundary bypasses;
- Personal information accidentally included in tests, logs, or build outputs.

仅影响第三方服务正常可用性、学校或平台自身的访问控制、没有安全影响的普通功能
缺陷以及社会工程问题不在本项目安全处理范围内。

Issues that only affect third-party availability, university or platform access
controls, ordinary feature defects without a security impact, and social
engineering are outside this project's security scope.

## 测试要求 / Testing requirements

请仅使用本人账号和自有测试数据。不得访问他人数据、进行大流量或拒绝服务测试、
干扰学校或第三方服务，或在未获授权的情况下测试非本人设备与账户。

Use only your own accounts and test data. Do not access other people's data,
perform high-volume or denial-of-service testing, disrupt university or
third-party services, or test devices and accounts you are not authorized to
use.

## 处理方式 / Handling

维护者会尽力确认问题、限制影响并在必要时发布修复。处理完成前，请避免公开技术
细节、有效凭据和可直接利用的复现步骤。

The maintainer will make a best effort to validate the report, limit impact, and
release a fix when needed. Avoid publishing technical details, live credentials,
or directly exploitable reproduction steps before handling is complete.
