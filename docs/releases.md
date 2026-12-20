# 构建与发布

## 仓库配置

允许 GitHub Actions 创建拉取请求。发布任务需要创建标签、发布 Release 和提交更新清单的权限。普通贡献者提交 PR 不需要配置发布密钥。

| 用途 | GitHub Actions 配置 |
| --- | --- |
| Android 签名 | Secrets：`SIGNING_KEY`（Base64 编码的 JKS）、`ALIAS`、`KEYSTORE_PASSWORD` |
| 更新清单 | Secret：`UPDATE_SIGNING_KEY`（Ed25519 私钥），对应公钥为 `updates/public-key.txt` |
| 生活服务 | Secrets：`PANGGUI_API_SECRET`、`HUI798_SIGN_SALT`，可选 `HUI798_API_GATEWAY` |
| [使用统计](analytics.md) | Secrets：`UMENG_APP_KEY`、`UMENG_IOS_APP_KEY`；Variable：`UMENG_CHANNEL` |

默认使用 `GITHUB_TOKEN`。如需让机器人创建的 PR 触发检查，可配置 `RELEASE_PLEASE_TOKEN`；更新任务需要单独授权时使用 `UPDATE_PUBLISH_TOKEN`。

## 发布流程

1. 将代码合并到 `main`（正式版）或 `beta`（测试版）。Release Please 根据提交内容维护版本 PR，可手动运行 **Check Release PR** 检查。
2. 核对版本和更新说明。默认发布双端；如只发布一端，在版本 PR 添加 `release:android` 或 `release:ios`，不能同时添加。
3. 合并版本 PR 后，**Build** 创建草稿，构建签名 APK 或未签名 IPA。检查 Release 附件和各平台的更新清单任务。

版本名取自 `version.txt`。Android 本地开发编号为 `9`，CI 构建编号为 `100000 + GITHUB_RUN_NUMBER`，由 `ci-version.properties` 配置。重跑同一次工作流不会增加编号。

## 更新清单

`updates/policy.json` 定义各平台、各渠道的强制更新范围，`updates/sources.json` 定义下载来源。发布任务先验证安装包并写入签名清单，再更新对应平台和渠道的 `latest.json`。

如果 Release 已发布但清单任务失败，排除错误后运行 **Publish app update metadata**，选择原标签和平台。首次手动发布 Android 清单且没有已有记录时提供证书指纹 `APK_SIGNER_SHA256`。不要手工修改已签名的文件。
