package com.cst3492.ticket.audit;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;
import com.cst3492.ticket.api.ApiSession;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.time.Instant;

import static com.cst3492.ticket.api.ApiSession.*;
import static org.junit.jupiter.api.Assertions.*;

/** Opt in against a disposable local WildFly instance with the README demo accounts. */
@EnabledIfSystemProperty(named = "smartticket.asyncIT", matches = "true")
class AuditNotificationIT {
    private static JsonArray await(ApiSession client, String path, long ticket, int count) throws Exception {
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

    @ParameterizedTest
    @ValueSource(strings = {"APPROVE", "REJECT"})
    void submissionDecisionTimelineAndInboxIsolation(String decision) throws Exception {
        var guest = new ApiSession();
        call(guest, "/notifications", null, 401);
        call(guest, "/tickets/1/audit", null, 401);
        call(guest, "/notifications/1/read", JsonValue.EMPTY_JSON_OBJECT, 401);
        var owner = login("employee");
        var other = login("employee2");
        var admin = login("admin");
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
        other.error(path + "/audit", null, 404, "TICKET_NOT_FOUND");
        var submitted = await(admin, path + "/audit", id, 2);
        assertEquals("TICKET_SUBMITTED", submitted.getJsonObject(0).getString("action"));
        assertEquals(ticket.getString("aiMode").equals("FALLBACK") ? "AI_FALLBACK" : "AI_ASSESSED",
                submitted.getJsonObject(1).getString("action"));
        var pending = await(admin, "/notifications", id, 1).getJsonObject(0);
        assertFalse(pending.getBoolean("read"));
        call(owner, "/notifications/" + pending.getInt("id") + "/read", JsonValue.EMPTY_JSON_OBJECT, 404);
        var body = Json.createObjectBuilder().add("decision", decision).add("comment", "private-demo").build();
        var decided = call(admin, path + "/decision", body, 200).asJsonObject();
        admin.error(path + "/decision", body, 409, "INVALID_TICKET_STATE");
        String expected = decision.equals("APPROVE") ? "APPROVED" : "REJECTED";
        assertEquals(expected, decided.getString("status"));
        var detail = call(owner, path, null, 200).asJsonObject();
        assertEquals(expected, detail.getString("status"));
        assertEquals(decision, detail.getJsonObject("approval").getString("decision"));
        var timeline = await(owner, path + "/audit", id, 3);
        assertEquals(timeline, await(admin, path + "/audit", id, 3));
        var last = timeline.getJsonObject(2);
        assertEquals(expected, last.getString("action"));
        assertEquals("admin", last.getJsonObject("actor").getString("username"));
        assertFalse(timeline.toString().contains("private-demo"));
        assertFalse(timeline.toString().contains("passwordHash"));
        assertTrue(Math.abs(java.time.Duration.between(Instant.parse(last.getString("createdAt")),
                Instant.parse(decided.getJsonObject("approval").getString("createdAt"))).toMillis()) <= 1);
        var message = await(owner, "/notifications", id, 1).getJsonObject(0);
        assertFalse(message.getBoolean("read"));
        assertTrue(message.getString("message").contains(decision.equals("APPROVE") ? "通过" : "驳回"));
        String read = "/notifications/" + message.getInt("id") + "/read";
        other.error(read, JsonValue.EMPTY_JSON_OBJECT, 404, "NOTIFICATION_NOT_FOUND");
        admin.error(read, JsonValue.EMPTY_JSON_OBJECT, 404, "NOTIFICATION_NOT_FOUND");
        assertTrue(call(other, "/notifications", null, 200).asJsonArray().stream()
                .noneMatch(n -> n.asJsonObject().getInt("ticketId") == id));
        assertFalse(await(owner, "/notifications", id, 1).getJsonObject(0).getBoolean("read"));
        call(owner, read, JsonValue.EMPTY_JSON_OBJECT, 204);
        call(owner, read, JsonValue.EMPTY_JSON_OBJECT, 204);
        assertTrue(await(owner, "/notifications", id, 1).getJsonObject(0).getBoolean("read"));
        System.out.printf("ticket=%d mode=%s decision=%s audit=3 inbox=ok ownership=ok%n",
                id, ticket.getString("aiMode"), decision);
    }
}
