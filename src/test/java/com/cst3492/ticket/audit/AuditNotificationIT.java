package com.cst3492.ticket.audit;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.StringReader;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/** Opt in against a disposable local WildFly instance with the README demo accounts. */
@EnabledIfSystemProperty(named = "smartticket.asyncIT", matches = "true")
class AuditNotificationIT {
    private static final String API = "http://127.0.0.1:" + Integer.getInteger("smartticket.port", 8080) + "/api";

    private static HttpClient session() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    }

    private static JsonValue call(HttpClient client, String path, JsonObject payload, int status) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(API + path)).timeout(java.time.Duration.ofSeconds(5));
        if (payload != null) {
            request.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(payload.toString()));
        }
        var response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(status, response.statusCode(), path);
        if (status >= 400 || status == 204) return JsonValue.NULL;
        try (var reader = Json.createReader(new StringReader(response.body()))) {
            return reader.readValue();
        }
    }

    private static HttpClient login(String username) throws Exception {
        var client = session();
        call(client, "/auth/login", Json.createObjectBuilder().add("username", username)
                .add("password", username.equals("admin") ? "admin123" : "employee123").build(), 200);
        return client;
    }

    private static JsonArray await(HttpClient client, String path, long ticket, int count) throws Exception {
        long deadline = System.nanoTime() + 5_000_000_000L;
        do {
            var rows = call(client, path, null, 200).asJsonArray();
            var matches = Json.createArrayBuilder();
            for (JsonObject row : rows.getValuesAs(JsonObject.class)) {
                if (row.getJsonNumber("ticketId").longValue() == ticket) matches.add(row);
            }
            var result = matches.build();
            if (result.size() >= count) {
                assertEquals(count, result.size(), path);
                return result;
            }
            Thread.sleep(100);
        } while (System.nanoTime() < deadline);
        return fail("Timeout waiting for " + path);
    }

    @Test
    void submissionDecisionTimelineAndInboxIsolation() throws Exception {
        var guest = session();
        call(guest, "/notifications", null, 401);
        call(guest, "/tickets/1/audit", null, 401);
        call(guest, "/notifications/1/read", JsonValue.EMPTY_JSON_OBJECT, 401);
        var owner = login("employee");
        var other = login("employee2");
        var admin = login("admin");
        for (String decision : new String[]{"APPROVE", "REJECT"}) {
            var ticket = call(owner, "/tickets", Json.createObjectBuilder()
                    .add("title", "VPN demo").add("description", "Fictional connection issue").build(), 201)
                    .asJsonObject();
            long id = ticket.getJsonNumber("id").longValue();
            String path = "/tickets/" + id;
            assertEquals(System.getProperty("smartticket.expectedMode", "MOCK"), ticket.getString("aiMode"));
            assertEquals("PENDING_APPROVAL", ticket.getString("status"));
            var stored = call(owner, path, null, 200).asJsonObject();
            for (String key : new String[]{"aiMode", "category", "priority", "riskLevel", "summary", "suggestion"}) {
                assertFalse(stored.getString(key).isBlank());
                assertEquals(ticket.getString(key), stored.getString(key));
            }
            call(other, path + "/audit", null, 404);
            var submitted = await(admin, path + "/audit", id, 2);
            assertEquals("TICKET_SUBMITTED", submitted.getJsonObject(0).getString("action"));
            assertEquals(ticket.getString("aiMode").equals("FALLBACK") ? "AI_FALLBACK" : "AI_ASSESSED",
                    submitted.getJsonObject(1).getString("action"));
            var pending = await(admin, "/notifications", id, 1).getJsonObject(0);
            assertFalse(pending.getBoolean("read"));
            call(owner, "/notifications/" + pending.getInt("id") + "/read", JsonValue.EMPTY_JSON_OBJECT, 404);
            var body = Json.createObjectBuilder().add("decision", decision).add("comment", "private-demo").build();
            var decided = call(admin, path + "/decision", body, 200).asJsonObject();
            call(admin, path + "/decision", body, 409);
            var timeline = await(owner, path + "/audit", id, 3);
            assertEquals(timeline, await(admin, path + "/audit", id, 3));
            var last = timeline.getJsonObject(2);
            assertEquals(decision.equals("APPROVE") ? "APPROVED" : "REJECTED", last.getString("action"));
            assertEquals("admin", last.getJsonObject("actor").getString("username"));
            assertFalse(timeline.toString().contains("private-demo"));
            assertFalse(timeline.toString().contains("passwordHash"));
            assertTrue(Math.abs(java.time.Duration.between(Instant.parse(last.getString("createdAt")),
                    Instant.parse(decided.getJsonObject("approval").getString("createdAt"))).toMillis()) <= 1);
            var message = await(owner, "/notifications", id, 1).getJsonObject(0);
            assertFalse(message.getBoolean("read"));
            assertTrue(message.getString("message").contains(decision.equals("APPROVE") ? "通过" : "驳回"));
            String read = "/notifications/" + message.getInt("id") + "/read";
            call(other, read, JsonValue.EMPTY_JSON_OBJECT, 404);
            call(admin, read, JsonValue.EMPTY_JSON_OBJECT, 404);
            assertTrue(call(other, "/notifications", null, 200).asJsonArray().stream()
                    .noneMatch(n -> n.asJsonObject().getInt("ticketId") == id));
            call(owner, read, JsonValue.EMPTY_JSON_OBJECT, 204);
            call(owner, read, JsonValue.EMPTY_JSON_OBJECT, 204);
            assertTrue(await(owner, "/notifications", id, 1).getJsonObject(0).getBoolean("read"));
            System.out.printf("ticket=%d mode=%s decision=%s audit=3 inbox=ok ownership=ok%n",
                    id, ticket.getString("aiMode"), decision);
        }
    }
}
