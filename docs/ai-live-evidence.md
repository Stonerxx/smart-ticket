# #3 真实模型调用验证

2026-12-20 的首次真实调用早于外发脱敏修订；修订后的请求体先由本地 HTTP 替身验证。2026-12-22 在脱敏修订后再次调用真实模型并通过 `LiveAiIT`，同时经 WildFly `/api/tickets` 完成了一次完整提交验证，见下方“2026-12-22 脱敏后的真实调用复测”。

2026-12-20 在本机通过 `LiveAiIT` 调用同济大学人工智能服务平台的 `DeepSeek-V4.1-Flash`（配置的模型 ID）。使用 Chat Completions 和 `smart-ticket-v1` 提示词。调用路径经过 DefaultAiAssessmentService、OpenAiCompatibleProvider、JSON-P 校验，未经过 WildFly 或数据库。

- 虚构标题为“演示工单：VPN 连接失败”。
- 虚构描述为“虚构员工在测试电脑上无法连接 VPN，请协助检查客户端配置。”
- 以下为本机 `target/ai-live.log` 的脱敏摘录。原始请求头、响应全文及密钥均不随证据保存。

```text
Fictional ticket: mode=LLM category=IT_SUPPORT priority=MEDIUM risk=LOW summaryLength=31 suggestionLength=47
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Finished at: 2026-12-20T19:50:57+08:00
```

三个枚举通过解析，摘要与建议非空且未超过 200 / 500 的长度限制。测试要求模式为 LLM，MOCK 或 FALLBACK 均会失败。没有记录模型原文，不能据此认定建议内容正确。

## 2026-12-22 脱敏后的真实调用复测

在本机配置 `SMARTTICKET_AI_PROVIDER=openai-compatible`、`SMARTTICKET_AI_MODEL=DeepSeek-V4.1-Flash` 和本机 `.env` 中的密钥后（`.env` 被 Git 忽略，密钥不写入本文件），重新执行：

```sh
mvn -B -ntp '-Dtest=LiveAiIT' '-Dsmartticket.live=true' test
```

仍使用虚构 VPN 工单，脱敏修订后的请求经 `DefaultAiAssessmentService → OpenAiCompatibleProvider → JSON-P` 校验，结果：

```text
Fictional ticket: mode=LLM category=IT_SUPPORT priority=MEDIUM risk=LOW summaryLength=51 suggestionLength=105
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

随后将 `.env` 中的 `SMARTTICKET_AI_*` 变量加载到 WildFly 进程环境（WAR 不会自行读取 `.env`），对已部署的实例提交虚构工单。`POST /api/tickets` 在约 1.7 秒内返回 `status=PENDING_APPROVAL`、`aiMode=LLM`、`aiModel=DeepSeek-V4.1-Flash`、`category=IT_SUPPORT`、`priority=MEDIUM`、`riskLevel=LOW`；审计时间线中生成了 `AI_ASSESSED` 记录。检查 `server.log` 未发现 API Key；密钥、原始请求头和完整模型响应均未保存。

## 复现与人工检查

按 README 的 AI 评估与验证章节配置。首次测试时本机 JVM 使用系统代理，平台返回 HTTP 403；同机直连成功。如有相同情况，先确认网络策略允许直连，再按需把同济域名加入测试 JVM 已有的代理例外。本次仅为该测试进程指定以下参数，未更改全局设置。

```sh
mvn -Dtest=LiveAiIT -Dsmartticket.live=true \
  '-DargLine=-Dhttp.nonProxyHosts=agi.tongji.edu.cn|localhost|127.* -DsocksNonProxyHosts=agi.tongji.edu.cn|localhost|127.*' test
```

重复调用可能产生费用，结果可变。人工验收请用虚构工单检查摘要是否准确、建议是否可执行、有无敏感信息及越权审批表述。部署时另行确认工单详情中的模式、字段和持久化结果。
