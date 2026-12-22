package com.cst3492.ticket.api;

import io.restassured.config.HttpClientConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.filter.session.SessionFilter;
import io.restassured.specification.RequestSpecification;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;

import java.io.StringReader;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.*;

/** One cookie per actor. Only target disposable, loopback deployments. */
public final class ApiSession {
    private final SessionFilter cookie = new SessionFilter();

    private RequestSpecification request() {
        return given().baseUri("http://127.0.0.1").port(Integer.parseInt(System.getProperty("smartticket.port", "8080")))
                .basePath("/api").filter(cookie).redirects().follow(false)
                .config(RestAssuredConfig.config().httpClient(HttpClientConfig.httpClientConfig()
                        .setParam("http.connection.timeout", 3000).setParam("http.socket.timeout", 10000)))
                .accept("application/json");
    }

    public static ApiSession login(String username) {
        var client = new ApiSession();
        var user = call(client, "/auth/login", Json.createObjectBuilder().add("username", username)
                .add("password", username.equals("admin") ? "admin123" : "employee123").build(), 200).asJsonObject();
        assertEquals(username, user.getString("username"));
        assertEquals(username.equals("admin") ? "ADMIN" : "EMPLOYEE", user.getString("role"));
        return client;
    }

    /** A null payload selects GET. POST bodies are serialized explicitly with JSON-P. */
    public static JsonValue call(ApiSession client, String path, JsonObject payload, int status) {
        var request = client.request();
        var response = payload == null ? request.get(path)
                : request.contentType("application/json; charset=UTF-8").body(payload.toString()).post(path);
        assertEquals(status, response.statusCode(), path);
        if (status == 204) {
            assertEquals(0, response.asByteArray().length, path);
            return JsonValue.NULL;
        }
        assertTrue(response.contentType().startsWith("application/json"), path);
        try (var reader = Json.createReader(new StringReader(response.asString()))) {
            return reader.readValue();
        }
    }

    public void error(String path, JsonObject payload, int status, String code) {
        var error = call(this, path, payload, status).asJsonObject();
        assertEquals(code, error.getString("code"), path);
        assertFalse(error.getString("message").isBlank(), path);
    }
}
