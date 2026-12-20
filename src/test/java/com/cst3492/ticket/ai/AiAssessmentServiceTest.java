package com.cst3492.ticket.ai;

import com.cst3492.ticket.ticket.AiMode;
import com.cst3492.ticket.ticket.Category;
import com.cst3492.ticket.ticket.Priority;
import com.cst3492.ticket.ticket.RiskLevel;
import com.sun.net.httpserver.HttpServer;
import jakarta.json.Json;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.StringReader;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class AiAssessmentServiceTest {
    private static final String VALID = """
            {"category":"IT_SUPPORT","priority":"HIGH","riskLevel":"LOW",
             "summary":"网络中断","suggestion":"检查配置","aiMode":"MOCK","aiModel":"ignored"}
            """;
    private HttpServer server;
    private final AtomicReference<String> request = new AtomicReference<>();
    private final AtomicReference<String> auth = new AtomicReference<>();

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    private static Map<String, String> config(String base) {
        return new HashMap<>(Map.of("SMARTTICKET_AI_PROVIDER", "openai-compatible",
                "SMARTTICKET_AI_BASE_URL", base, "SMARTTICKET_AI_API_KEY", "fictional-token",
                "SMARTTICKET_AI_MODEL", "test-model", "SMARTTICKET_AI_TIMEOUT_SECONDS", "1"));
    }

    private DefaultAiAssessmentService stub(int status, String body, boolean stall) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            try (exchange) {
                auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
                request.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status, bytes.length);
                if (stall) {
                    try {
                        Thread.sleep(3000);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
                exchange.getResponseBody().write(bytes);
            }
        });
        server.start();
        return new DefaultAiAssessmentService(config("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/"));
    }

    private static String response(String content) {
        return Json.createObjectBuilder().add("choices", Json.createArrayBuilder().add(Json.createObjectBuilder()
                .add("message", Json.createObjectBuilder().add("content", content)))).build().toString();
    }

    @Test
    void sendsOnlyTicketDataAndUsesServerMetadata() throws IOException {
        var service = stub(200, response(VALID), false);
        var result = service.assess("VPN \"测试\"", "连接\n失败");
        assertEquals(new AiAssessment(Category.IT_SUPPORT, Priority.HIGH, RiskLevel.LOW,
                "网络中断", "检查配置", AiMode.LLM, "test-model"), result);
        assertEquals("Bearer fictional-token", auth.get());
        assertFalse(request.get().contains("fictional-token"));
        try (var reader = Json.createReader(new StringReader(request.get()))) {
            var payload = reader.readObject();
            assertEquals("test-model", payload.getString("model"));
            assertFalse(payload.getBoolean("stream"));
            assertEquals(1000, payload.getInt("max_tokens"));
            var messages = payload.getJsonArray("messages");
            assertEquals(2, messages.size());
            assertEquals("system", messages.getJsonObject(0).getString("role"));
            assertEquals("user", messages.getJsonObject(1).getString("role"));
            assertEquals(Json.createObjectBuilder().add("title", "VPN \"测试\"").add("description", "连接\n失败")
                    .build().toString(), messages.getJsonObject(1).getString("content"));
        }
    }

    @ParameterizedTest
    @CsvSource({
            "报销系统登录失败,需要提交发票,IT_SUPPORT,MEDIUM,MEDIUM",
            "申请报销,电脑采购发票,FINANCE,MEDIUM,MEDIUM",
            "会议室预订,讨论发票和请假制度,ADMINISTRATION,MEDIUM,MEDIUM",
            "请假申请,已通过网络提交,HR,MEDIUM,MEDIUM",
            "申请帮助,入职手续,HR,MEDIUM,MEDIUM",
            "办公网络中断,紧急恢复,IT_SUPPORT,HIGH,MEDIUM",
            "VPN连接,非紧急且未发生泄露,IT_SUPPORT,MEDIUM,MEDIUM",
            "紧急联系人更新,不涉及权限,OTHER,MEDIUM,MEDIUM",
            "VPN,non-urgent password reset,IT_SUPPORT,MEDIUM,HIGH",
            "Invoice,not urgent,FINANCE,MEDIUM,MEDIUM",
            "invoiced,surgent vpns,OTHER,MEDIUM,MEDIUM",
            "特殊申请,不是报销而是请假,HR,MEDIUM,MEDIUM",
            "报销系统权限,无权限访问,IT_SUPPORT,MEDIUM,HIGH",
            "测试申请,密码泄露且服务中断,IT_SUPPORT,HIGH,HIGH",
            "日常咨询,网络未中断,IT_SUPPORT,MEDIUM,MEDIUM",
            "会议室申请,非紧急但发现泄露,ADMINISTRATION,MEDIUM,HIGH",
            "普通咨询,未分类事项,OTHER,MEDIUM,MEDIUM"
    })
    void fallbackBusinessRules(String title, String body, Category category, Priority priority, RiskLevel risk) {
        var service = new DefaultAiAssessmentService((t, d) -> { throw new IOException(); });
        var result = service.assess(title, body);
        assertEquals(AiMode.FALLBACK, result.aiMode());
        assertEquals(category, result.category());
        assertEquals(priority, result.priority());
        assertEquals(risk, result.riskLevel());
    }

    @Test
    void redactsBothFieldsOnTheWire() throws IOException {
        var service = stub(200, response(VALID), false);
        var result = service.assess("VPN demo.user@example.invalid 139-0000-0000",
                "姓名：测试甲，工号：T1234；终端 192.0.2.123\n密码：fake pass! 123\n连接失败");
        assertEquals(AiMode.LLM, result.aiMode());
        String wire = request.get();
        for (String secret : new String[]{"demo.user", "139", "测试甲", "T1234", "192.0.2", "fake", "pass!"}) {
            assertFalse(wire.contains(secret), secret);
        }
        assertTrue(wire.contains("VPN"));
        assertTrue(wire.contains("连接失败"));
        assertEquals("Bearer fictional-token", auth.get());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Authorization: Bearer dummy-value", "API_KEY=demo-token", "sk-abcdefgh1234",
            "11000020000101000X", "+86 139 0000 0000", "1234 5678 9012 3456", "guest@example.invalid",
            "验证码为123456", "password = fake value", "学号：S123456", "token: sample"})
    void masksSensitiveValues(String sample) {
        assertTrue(TicketRedactor.mask(sample).matches("\\[[^]]+已隐藏\\]"));
    }

    @Test
    void preservesLocalRiskSignalsAfterRemoteFailure() throws IOException {
        var result = stub(503, "{}", false).assess("VPN", "密码：fake-value");
        assertFalse(request.get().contains("fake-value"));
        assertEquals(AiMode.FALLBACK, result.aiMode());
        assertEquals(RiskLevel.HIGH, result.riskLevel());
    }

    @Test
    void defaultIsDeterministicMock() {
        var service = new DefaultAiAssessmentService(Map.of());
        var result = service.assess("VPN", "连接失败");
        assertEquals(AiMode.MOCK, result.aiMode());
        assertEquals(result, service.assess("VPN", "连接失败"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"API_KEY", "MODEL", "BASE_URL", "TIMEOUT_SECONDS", "PROVIDER"})
    void invalidSettingsUseCompleteRules(String field) {
        var env = config("https://example.invalid/v1");
        env.put("SMARTTICKET_AI_" + field, "TIMEOUT_SECONDS".equals(field) ? "0" : " ");
        var service = new DefaultAiAssessmentService(env);
        var result = service.assess("紧急 VPN 权限", "虚构测试");
        assertEquals(AiMode.FALLBACK, result.aiMode());
        assertEquals(Category.IT_SUPPORT, result.category());
        assertEquals(Priority.HIGH, result.priority());
        assertEquals(RiskLevel.HIGH, result.riskLevel());
        assertFalse(result.summary().isBlank());
        assertFalse(result.suggestion().isBlank());
        assertEquals(result, service.assess("紧急 VPN 权限", "虚构测试"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "{}", "[]", "null", "badEnum", "blank", "missing", "tooLong",
            "wrongType", "trailing", "nullField", "longSuggestion"})
    void rejectsMalformedModelResults(String sample) throws IOException {
        String content = switch (sample) {
            case "badEnum" -> VALID.replace("IT_SUPPORT", "UNKNOWN");
            case "blank" -> VALID.replace("网络中断", "  ");
            case "missing" -> VALID.replace("riskLevel", "other");
            case "tooLong" -> VALID.replace("网络中断", "甲".repeat(201));
            case "longSuggestion" -> VALID.replace("检查配置", "乙".repeat(501));
            case "wrongType" -> VALID.replace("\"HIGH\"", "123");
            case "nullField" -> VALID.replace("\"检查配置\"", "null");
            case "trailing" -> VALID + "{}";
            default -> sample;
        };
        assertEquals(AiMode.FALLBACK, stub(200, response(content), false).assess("VPN", "测试").aiMode());
    }

    @Test
    void acceptsExactLengthLimits() {
        var result = OpenAiCompatibleProvider.parseAssessment(VALID.replace("网络中断", "甲".repeat(200))
                .replace("检查配置", "乙".repeat(500)), "test-model");
        assertEquals(AiMode.LLM, result.aiMode());
    }

    @Test
    void rejectsHttpErrorEvenWithValidBody() throws IOException {
        assertEquals(AiMode.FALLBACK, stub(429, response(VALID), false).assess("VPN", "测试").aiMode());
    }

    @Test
    void rejectsMissingChoices() throws IOException {
        assertEquals(AiMode.FALLBACK, stub(200, "{}", false).assess("VPN", "测试").aiMode());
    }

    @Test
    void timesOutOnStalledResponseBody() throws IOException {
        var service = stub(200, response(VALID), true);
        assertTimeout(Duration.ofMillis(2500), () ->
                assertEquals(AiMode.FALLBACK, service.assess("VPN", "测试").aiMode()));
        assertNotNull(request.get());
    }

    @Test
    void restoresInterrupt() {
        var service = new DefaultAiAssessmentService((title, description) -> { throw new InterruptedException(); });
        try {
            assertEquals(AiMode.FALLBACK, service.assess("VPN", "测试").aiMode());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }
}
