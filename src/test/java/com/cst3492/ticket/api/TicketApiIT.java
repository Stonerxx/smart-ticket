package com.cst3492.ticket.api;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import org.junit.jupiter.api.Test;

import static com.cst3492.ticket.api.ApiSession.*;
import static jakarta.json.JsonValue.EMPTY_JSON_OBJECT;
import static org.junit.jupiter.api.Assertions.*;

class TicketApiIT {
    private static JsonObject ticket(String title, String description) {
        return Json.createObjectBuilder().add("title", title).add("description", description).build();
    }

    @Test
    void deployedServiceIsReady() {
        var health = call(new ApiSession(), "/health", null, 200).asJsonObject();
        assertEquals("smart-ticket", health.getString("service"));
        assertEquals("UP", health.getString("status"));
    }

    @Test
    void failedLoginAndLogoutDoNotGrantAccess() {
        var guest = new ApiSession();
        guest.error("/auth/login", Json.createObjectBuilder().add("username", "employee")
                .add("password", "incorrect").build(), 401, "INVALID_CREDENTIALS");
        guest.error("/auth/me", null, 401, "UNAUTHENTICATED");
        guest.error("/tickets", null, 401, "UNAUTHENTICATED");
        guest.error("/tickets", ticket("VPN", "Offline"), 401, "UNAUTHENTICATED");
        var owner = login("employee");
        assertEquals("employee", call(owner, "/auth/me", null, 200).asJsonObject().getString("username"));
        call(owner, "/auth/logout", EMPTY_JSON_OBJECT, 204);
        owner.error("/auth/me", null, 401, "UNAUTHENTICATED");
        owner.error("/tickets", null, 401, "UNAUTHENTICATED");
    }

    @Test
    void invalidInputIsRejectedBeforeCreation() {
        var owner = login("employee");
        for (var body : new JsonObject[]{ticket("  ", "Offline"), ticket("VPN", " "),
                ticket("x".repeat(121), "Offline"), ticket("VPN", "x".repeat(4001))}) {
            owner.error("/tickets", body, 400, "VALIDATION_FAILED");
        }
        owner.error("/tickets?status=INVALID", null, 400, "VALIDATION_FAILED");
    }

    @Test
    void onlyAdminMayDecideAndInvalidRequestsLeaveTicketPending() {
        var owner = login("employee");
        var other = login("employee2");
        var admin = login("admin");
        var body = ticket("虚构 VPN 连接失败", "Fictional test case");
        admin.error("/tickets", body, 403, "FORBIDDEN");
        var created = call(owner, "/tickets", body, 201).asJsonObject();
        assertEquals(body.getString("title"), created.getString("title"));
        long id = created.getJsonNumber("id").longValueExact();
        String path = "/tickets/" + id;
        assertTrue(listed(owner, id));
        assertTrue(listed(admin, id));
        assertFalse(listed(other, id));
        other.error(path, null, 404, "TICKET_NOT_FOUND");

        String decision = path + "/decision";
        var approve = Json.createObjectBuilder().add("decision", "APPROVE").build();
        new ApiSession().error(decision, approve, 401, "UNAUTHENTICATED");
        owner.error(decision, approve, 403, "FORBIDDEN");
        admin.error(decision, EMPTY_JSON_OBJECT, 400, "VALIDATION_FAILED");
        admin.error(decision, Json.createObjectBuilder().add("decision", "INVALID").build(), 400, "BAD_REQUEST");
        admin.error(decision, Json.createObjectBuilder(approve).add("comment", "x".repeat(1001)).build(),
                400, "VALIDATION_FAILED");
        assertEquals("PENDING_APPROVAL", call(owner, path, null, 200).asJsonObject().getString("status"));
        call(admin, decision, approve, 200);
        assertFalse(listed(owner, id));
    }

    private static boolean listed(ApiSession user, long id) {
        return call(user, "/tickets?status=PENDING_APPROVAL", null, 200).asJsonArray().stream()
                .anyMatch(row -> row.asJsonObject().getJsonNumber("id").longValueExact() == id);
    }
}
