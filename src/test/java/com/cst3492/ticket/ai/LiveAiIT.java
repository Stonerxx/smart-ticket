package com.cst3492.ticket.ai;

import com.cst3492.ticket.ticket.AiMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Explicit opt-in only. No request or response body is printed. */
@EnabledIfSystemProperty(named = "smartticket.live", matches = "true")
class LiveAiIT {
    @Test
    void verifiesFictionalTicket() throws IOException {
        var config = new HashMap<String, String>();
        for (String line : Files.readAllLines(Path.of(".env"))) {
            String[] parts = line.split("=", 2);
            if (parts.length == 2 && parts[0].startsWith("SMARTTICKET_AI_")) {
                config.put(parts[0], parts[1].strip());
            }
        }
        var result = new DefaultAiAssessmentService(config).assess(
                "演示工单：VPN 连接失败", "虚构员工在测试电脑上无法连接 VPN，请协助检查客户端配置。");
        assertEquals(AiMode.LLM, result.aiMode(), "Check AI settings, network, timeout and output format");
        System.out.printf("Fictional ticket: mode=%s category=%s priority=%s risk=%s summaryLength=%d suggestionLength=%d%n",
                result.aiMode(), result.category(), result.priority(), result.riskLevel(),
                result.summary().length(), result.suggestion().length());
    }
}
