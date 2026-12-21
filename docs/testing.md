# 跨模块测试与复现（Issue #5）

各模块主责人维护本人新增逻辑的单元测试。雷凯维护测试配置、跨模块用例和覆盖审查。变更接口或错误码时同步检查 OpenAPI 和下表断言。

## 复现步骤

1. 使用 JDK 17、Maven 3.9，运行 `mvn clean verify`。首次构建需下载依赖。默认 Surefire 运行 `*Test`，不读取本地密钥文件，不需要 WildFly。AI 异常响应由本机 HTTP 替身提供。
2. 将本次生成的 `target/smart-ticket.war` 部署到独立 WildFly 31 根上下文，配置 `java:jboss/datasources/SmartTicketDS` 和 README 演示账号。下表端口是示例，可替换为测试实例实际端口。每次变更环境变量后重启服务。
3. 运行对应命令。`smartticket.expectedMode` 只校验结果，不切换服务端模式。每次运行写入三张虚构工单，使用返回的 ID 匹配审计和通知。使用可丢弃的库，按需重建。不要连接生产库或配置真实密钥。

| 服务端环境 | 命令 |
| --- | --- |
| `SMARTTICKET_AI_PROVIDER=mock` | `mvn -Papi-it -Dsmartticket.port=19080 verify` |
| `SMARTTICKET_AI_PROVIDER=openai-compatible`，取消设置 `SMARTTICKET_AI_API_KEY`，模型 `SMARTTICKET_AI_MODEL=offline`，地址 `SMARTTICKET_AI_BASE_URL=http://127.0.0.1:1/v1` | `mvn -Papi-it -Dsmartticket.port=19180 -Dsmartticket.expectedMode=FALLBACK verify` |

Failsafe 仅选择 `api/*IT` 和 `AuditNotificationIT`，不执行 `LiveAiIT`。检查 `target/surefire-reports/` 和 `target/failsafe-reports/` 中的 XML 和文本，确认两类测试都执行且没有失败、错误或跳过。下一轮会覆盖同名报告，留证前按模式分别保存。`clean` 会删除整个 `target/`。

## 测试矩阵

| 测试 | 关键断言 |
| --- | --- |
| TicketApiIT · 健康与会话 | 服务名与 UP；错误密码、匿名访问、退出后重用会话均为 401；登录后身份与角色正确。 |
| TicketApiIT · 工单校验 | 空白标题或描述、121 字标题、4001 字描述、未知筛选状态返回 400 和 VALIDATION_FAILED。 |
| TicketApiIT · 权限和审批 | 管理员提交、员工审批返回 403；他人工单在列表中不可见，详情返回 404；缺失或非法决定、1001 字意见均返回 400。失败后状态仍待审批，通过后移出待审列表。 |
| AuditNotificationIT · 通过和驳回 | 校验 AI 字段落库和对应审计事件、审批终态、重复审批 409、审计时间及隐私、收件人隔离、越权已读无副作用和重复已读 204。按工单轮询，等待窗口 5 秒。 |
| AuditServiceTest | 本人以外的员工访问与工单不存在均返回同一 404 错误码，且不查询审计明细。 |
| 既有单元测试 | 认证、状态机、通知接收人、异步失败、AI 超时、非法 JSON、缺字段、脱敏与规则降级。异常模型输出在替身层验证，部署层验证缺密钥降级。 |

## 2026-12-21 本机结果与剩余风险

- JDK 17、Maven 3.9.9，仅复制 `pom.xml` 和 `src/` 到新目录，无 `.env`，`mvn clean verify` 通过 77 项。WAR 未发现 REST Assured、Groovy、JUnit、Mockito 或 `.env`。
- WildFly 31.0.1.Final、两套 H2 内存库。上述命令使用已缓存依赖加 `-o` 运行，MOCK 与 FALLBACK 各通过 77 项单元测试和 6 项 API 测试，均无跳过。两种模式复用同一套用例。原 #4 单独运行命令在 MOCK 下通过 2 项。
- 反向检查使用未监听的本机端口 1，6 项 API 测试连接失败，Failsafe 在 verify 阶段使构建失败。
- 当前覆盖顺序重复审批，未模拟两名管理员并发竞争；未验证会话自然超时。建议后端负责人结合事务与会话配置复核。异步轮询验证正常时限内的结果，不证明故障恢复或长期无重复。
- PostgreSQL、重启持久化待 #7 环境就绪后验证。真实模型按 README 单独执行，本轮未调用。浏览器交互另见[前端联调记录](web-integration.md)。
