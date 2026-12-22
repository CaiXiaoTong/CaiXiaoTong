# 更新清单配置

客户端和工作流共享 `public-key.txt` 中的 Ed25519 公钥，私钥只通过 Actions Secret `UPDATE_SIGNING_KEY` 提供。发布时确认公私钥匹配，不将私钥放入仓库、Release 或客户端。

## 配置

`policy.json` 的 `channels` 管理 Android，`platforms.ios` 管理 iOS，各有 stable / beta 两个独立策略。`sources.json` 管理 APK 候选来源。Android 使用 `{stable|beta}/`，iOS 使用 `ios/{stable|beta}/`，每个目录独立存放签名 latest 与不可变 manifest。`maxForcedVersionCode=0` 不强制，上限必须小于本平台目标 versionCode，已发布边界不得下降。变更填写原因，由发布任务签入清单，客户端不直接读取策略文件。

独立工作流 `Sync release packages to R2`（`.github/workflows/sync-r2.yml`）在构建发版后、签发更新清单前把同一 Release 的 APK、IPA 原样同步到 R2，也支持手动 `workflow_dispatch` 按 tag 补传历史版本，对象路径固定为 `{channel}/{tag}/{asset}`。自动同步默认关闭，配置 `R2_SYNC_ENABLED=true`、`R2_BUCKET` 以及 R2 的账户与 S3 访问密钥后才执行。同步不会重新编译或覆盖已有对象，写入前核对 GitHub 摘要；相同对象重复执行会直接跳过，同步异常不会阻断更新清单签发。

## 发布与维护

1. 配置更新私钥、APK 签名和仓库权限，按[构建与发版](../docs/releases.md)维护版本 PR。
2. Android 验证签名 APK 的包名、版本、渠道、签名、SHA-256 和至少五个独立 CDN 的完整内容。iOS 验证未签名 IPA 的 Info.plist、文件名、摘要和大小，不依赖 Android 工具或制品。
3. 先提交不可变清单并核对摘要，再切换签名 latest。前置失败保持旧指针。
4. 补发清单运行 `Publish app update metadata`，填写原 tag 并选择平台。`all` 只处理已有安装包；每日维护按平台和渠道分别查找有对应安装包的最高版本。

清单有效期 90 天，每日北京时间 08:30 检查，剩余不超过 14 天时校验并续签，策略和候选池变化也触发维护。自动发布从 keystore 导出公有证书指纹，清单保存 `signerSha256`，维护无需 APK 私钥。首次人工发布且无既有记录时提供 `APK_SIGNER_SHA256`，证书不一致拒绝发布。

客户端下载和安装校验见[应用更新](../docs/app-updates.md)，实际安装仍需 Android 未知来源授权与系统确认。
