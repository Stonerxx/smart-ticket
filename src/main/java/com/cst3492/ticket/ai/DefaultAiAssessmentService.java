package com.cst3492.ticket.ai;

import com.cst3492.ticket.ticket.AiMode;
import com.cst3492.ticket.ticket.Category;
import com.cst3492.ticket.ticket.Priority;
import com.cst3492.ticket.ticket.RiskLevel;
import jakarta.enterprise.context.ApplicationScoped;

import java.io.IOException;
import java.util.regex.Pattern;
import java.util.Map;
import java.util.logging.Logger;

@ApplicationScoped
public class DefaultAiAssessmentService implements AiAssessmentService {
    private static final Logger LOGGER = Logger.getLogger(DefaultAiAssessmentService.class.getName());
    private final AiProvider provider;

    public DefaultAiAssessmentService() {
        this(System.getenv());
    }

    DefaultAiAssessmentService(Map<String, String> env) {
        this(select(env));
    }

    DefaultAiAssessmentService(AiProvider provider) {
        this.provider = provider;
    }

    private static AiProvider select(Map<String, String> env) {
        String mode = env.getOrDefault("SMARTTICKET_AI_PROVIDER", "mock").strip();
        if ("mock".equals(mode)) {
            return (title, description) -> new AiAssessment(Category.IT_SUPPORT, Priority.MEDIUM,
                    RiskLevel.LOW, "模拟工单评估", "请人工核对申请内容和处理权限。", AiMode.MOCK, "mock-v1");
        }
        if ("openai-compatible".equals(mode)) {
            try {
                return new OpenAiCompatibleProvider(env);
            } catch (IllegalArgumentException invalidConfig) {
                // Invalid configuration must not prevent CDI initialization.
                return DefaultAiAssessmentService::fallback;
            }
        }
        return DefaultAiAssessmentService::fallback;
    }

    @Override
    public AiAssessment assess(String title, String description) {
        try {
            return provider.assess(title, description);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException failure) {
            // Never include provider messages, response bodies or stack traces.
            LOGGER.warning("AI provider failure: " + failure.getClass().getSimpleName());
        }
        return fallback(title, description);
    }

    private static final Pattern IT_FAULT = Pattern.compile(
            "(?i)(系统|平台|网站|客户端).{0,8}(故障|报错|崩溃|无法登录|打不开)|无法登录|登录失败|系统权限|账号开通|开通账号|密码重置|重置密码");
    private static final Pattern IT = Pattern.compile(
            "(?i)账号|帐号|权限|网络|电脑|打印机|密码|(?<![a-z0-9_])vpn(?![a-z0-9_])");
    private static final Pattern FINANCE = Pattern.compile("(?i)报销|发票|付款|退款|\\binvoices?\\b|\\breimbursement\\b");
    private static final Pattern HR = Pattern.compile("(?i)请假|休假|入职|离职|考勤|\\bleave\\s+request\\b");
    private static final Pattern ADMIN = Pattern.compile("办公用品|办公桌|办公椅|会议室|门禁卡|工位");
    private static final Pattern NEGATED = Pattern.compile(
            "(?i)(?:紧急联系人)|(?:并非|不是|不涉及|无需|没有|未发生|非|不|无|未)\\s*(?:紧急|中断|泄露|泄漏|报销|发票|请假)"
            + "|不涉及(?:权限|密码)|\\b(?:non|not)[ -]+urgent\\b|\\bno\\s+outage\\b");
    private static final Pattern URGENT = Pattern.compile("(?i)紧急|中断|宕机|\\burgent\\b|\\boutage\\b");
    private static final Pattern SENSITIVE = Pattern.compile(
            "(?i)权限|泄露|泄漏|密码|密钥|验证码|\\b(?:password|credentials|api[ _-]?key)\\b");

    private static Category classify(String text) {
        // A broken invoice/leave system needs IT support, not invoice/leave processing.
        if (IT_FAULT.matcher(text).find()) return Category.IT_SUPPORT;
        if (FINANCE.matcher(text).find()) return Category.FINANCE;
        if (HR.matcher(text).find()) return Category.HR;
        if (IT.matcher(text).find()) return Category.IT_SUPPORT;
        if (ADMIN.matcher(text).find()) return Category.ADMINISTRATION;
        return Category.OTHER;
    }

    private static AiAssessment fallback(String title, String description) {
        String subject = NEGATED.matcher(title).replaceAll(" ");
        String body = NEGATED.matcher(description).replaceAll(" ");
        Category category = classify(subject);
        if (category == Category.OTHER) {
            category = classify(body);
        }
        String text = subject + "\n" + body;
        boolean sensitive = SENSITIVE.matcher(text).find();
        boolean urgent = URGENT.matcher(text).find();
        return new AiAssessment(category, urgent ? Priority.HIGH : Priority.MEDIUM,
                sensitive ? RiskLevel.HIGH : RiskLevel.MEDIUM, "规则初判：" + category.name(),
                sensitive ? "涉及敏感操作，请核实身份和授权范围后再审批。" : "请人工核对申请内容、分类及办理条件。",
                AiMode.FALLBACK, null);
    }
}
