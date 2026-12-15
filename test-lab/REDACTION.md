# QA 归档脱敏记录

首次公开推送前，已对测试归档中带有本机或账号标识的文本做最小化脱敏。脱敏不改变测试步骤、事件、时间戳、模组版本、错误计数或 QA 报告、截图、世界存档与发布包。未脱敏原件只保存在本地被 `.gitignore` 排除的 `.tools/qa-redaction-backup/`，不属于提交或远端历史。

## 占位符

| 占位符 | 替换内容 |
|---|---|
| `REDACTED_USER` | Prism Launcher / Java 路径中的 Windows 账号名 |
| `REDACTED_PLAYER` | Minecraft 玩家名 |
| `REDACTED_PLAYER_ID` | Forge 启动参数中的玩家 UUID 文本 |
| `REDACTED_ACCESS_TOKEN` | `--accessToken` 的显示值；原日志中已经是 8 个问号，并非可用令牌 |
| `REDACTED_WORKSPACE` | 基线环境记录中的本机工作区绝对路径 |

`logs/forge-network-rejections-excerpt.txt`、JUnit 输出和其他 QA 文本不需要脱敏。代码、文档、发布物和截图未改写。

## 文件哈希

三份 `evidence.sha256` 中受影响的日志条目已改为指向脱敏后的归档字节；下表保留脱敏前后的 SHA-256，供审计追溯。

| 归档文件 | 原始 SHA-256 | 脱敏后 SHA-256 |
|---|---|---|
| `2026-12-15/logs/fabric-latest.log` | `59420f6d9c22a6ed13c06a550ef9c308cafdae7f4bff67bd6cefbd15ffa960e2` | `6b8d252088e4a6e39e778ed221150400aae5129c6a73e33cdcba4b1896857fe5` |
| `2026-12-15/logs/forge-latest.log` | `19ef04e0448813d5ce2dbbb4ab0d1152a1a65035cf0424966c47bbc26a540025` | `437b2463b44dce9d80b86f9b2c018ea59a084b8b57718639c10b2df3b01d9f7b` |
| `2026-12-15-v101/logs/fabric-v101-independent.log` | `f83058f7669d0f379d0685eaeb270ddedffb0d419b487b494c86d62da09dadc1` | `b06ca1c37b90970b9380ecfc733d8eec20d40cdfa399b8a594d6614ee05b168f` |
| `2026-12-15-v101/logs/forge-v101-independent.log` | `55d2960c8a654c2ac2f369c87e39307922df7b8dff45882fed3f9ed122cf4c24` | `0d9a78e22e6a8a9f5e5cebb052c7076ea46cc90746b3b9af99b3a0b2efd758b3` |
| `2026-12-15-v102/logs/fabric-v102-logo-test.log` | `00eb9d12742832f49439ae424ebb141564f4f75b326263a9e08c4ef98d8797f9` | `b2137fe7cc3fbc907be28f0de0f43678239d280ffcace60bed6b13af03a4f294` |
| `2026-12-15-v102/logs/forge-v102-logo-test.log` | `66f7600e40088d8792020625d0634a51d388dddc62cc115a778b0caa4b587d4f` | `7957b592621e1fd970809b9b2108fbc3ba7e7f4452eb11322d8d3ca8d63bc651` |
| `2026-12-15/environment.md` | `47f61a1231d53465751306ecc9b020ce550be800fe3b4b478c5d0ec634387c65` | `757d98bfaf17ad8b37615fb7014dec3383522c8149dea366605bbfa781441f32` |
