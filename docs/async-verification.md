# 异步审计与站内通知联调记录

2026-12-21，Java 17、WildFly 31.0.1.Final、独立 H2 内存数据源 `java:jboss/datasources/SmartTicketDS`。仅使用本机演示账号与虚构工单。未使用真实 API Key，未调用外部模型。

## 复现

1. 使用 JDK 17 运行 `mvn verify`。本次 75 项通过，含两名管理员分别收到通知、异步监听失败不影响提交结果的单元测试。
2. 在本机 WildFly 配置上述 H2 数据源，部署 `target/smart-ticket.war` 到根上下文。每次修改环境变量后重启实例。仅在可丢弃的测试库运行，测试会写入工单、审批记录、审计及通知。
3. 按下表选择场景，替换命令中的 HTTP 端口及预期模式。端口为本次使用的示例。每次运行均使用独立会话，逐张执行提交、重新读取、审批、重复审批和通知已读。

```sh
mvn -Dtest=AuditNotificationIT -Dsmartticket.asyncIT=true \
  -Dsmartticket.port=18280 -Dsmartticket.expectedMode=MOCK test
```

| 场景 | 服务端设置 | HTTP 端口 | 实测模式 | 通过 / 驳回 |
| --- | --- | --- | --- | --- |
| 离线模拟 | SMARTTICKET_AI_PROVIDER=mock | 18280 | MOCK | 均通过 |
| 缺密钥 | openai-compatible，未设置 SMARTTICKET_AI_API_KEY | 18380 | FALLBACK | 均通过 |
| 连接失败 | openai-compatible，虚构占位密钥，指向本机未监听端口 | 18480 | FALLBACK | 均通过 |

两个降级场景均设 `SMARTTICKET_AI_MODEL=offline` 和 `SMARTTICKET_AI_BASE_URL=http://127.0.0.1:1/v1`。连接失败用不可达端点模拟，未关闭机器网络。

## 核对结果

- 工单创建返回 201、PENDING_APPROVAL。重新查询后模式和五项 AI 字段与创建结果一致。提交者及管理员能看到同一时间线；通过和驳回分别得到三条记录，依次是提交、AI 评估或降级、审批决定。审批时间与持久化记录一致（允许 1 ms 精度差）。
- 未登录访问三个接口返回 401。另一员工查询审计返回 404，收件箱无其他员工的通知。管理员和其他员工均不能标记提交者的通知，越权返回 404。本人连续两次标记均为 204，再查询已读为真。重复审批返回 409。
- 本机无头 Chromium 在两个降级实例分别通过页面提交一张额外工单，刷新详情后能看到降级审计；管理员通知中心显示对应工单，已读请求为 204，无前端 mock 回退日志或页面异常。
- 集成测试文件为 `src/test/java/com/cst3492/ticket/audit/AuditNotificationIT.java`。异步落库使用最长 5 秒轮询。以下为本机测试输出节选，顺序同表中三种场景。

```text
ticket=3 mode=MOCK decision=APPROVE audit=3 inbox=ok ownership=ok
ticket=4 mode=MOCK decision=REJECT audit=3 inbox=ok ownership=ok
ticket=1 mode=FALLBACK decision=APPROVE audit=3 inbox=ok ownership=ok
ticket=2 mode=FALLBACK decision=REJECT audit=3 inbox=ok ownership=ok
ticket=1 mode=FALLBACK decision=APPROVE audit=3 inbox=ok ownership=ok
ticket=2 mode=FALLBACK decision=REJECT audit=3 inbox=ok ownership=ok
```

尚未覆盖 PostgreSQL、服务崩溃后的消息恢复或真实 LLM 与本分支的组合验证。当前 CDI 异步事件没有持久化重试机制，监听失败由发布方记录。

## 2026-12-21 人工评审后的前端回归

重新打包并部署到本机 WildFly 31 / H2，AI 使用 MOCK。以员工账号提交虚构 VPN 工单，用管理员账号查看待审批通知。通过 Playwright 在 Chromium 请求层分别模拟 HTTP 404、HTTP 501 和网络连接中断，不改变服务端数据或系统网络。

| 检查 | 三种故障下的结果 | 恢复真实接口后 |
| --- | --- | --- |
| 工单审计 | 显示错误与重试按钮，无虚构时间线 | 点击重试，恢复真实记录 |
| 通知中心 | 显示错误与重试按钮，无演示通知 | 点击重试，恢复真实列表 |
| 标记已读 | 提示失败，按钮可用、通知仍未读，无成功提示 | 真实 POST 返回 204，重新加载页面仍为已读 |

未观察到未捕获的页面异常。以上为浏览器专项验证，独立于 Maven 的 75 项测试。
