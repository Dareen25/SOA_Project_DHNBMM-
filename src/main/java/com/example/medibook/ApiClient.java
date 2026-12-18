package com.example.medibook;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Properties;

// Helper class to communicate with all Python Flask microservices via REST APIs
public class ApiClient {
    private static final Properties PROPS = new Properties();

    // Message shown whenever a service is down, too slow, or answers something unreadable
    public static final String UNAVAILABLE_MESSAGE =
            "This service is temporarily unavailable, please try again";

    // A booking makes the Appointment Service call four other services (each with
    // timeout=3), so the web app waits longer than 3 seconds for that one answer.
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);

    // Reusable HTTP client with a 3-second connection timeout
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    // Static block: runs once when the class loads to read URLs from config.properties
    static {
        try (InputStream input = ApiClient.class.getClassLoader()
                .getResourceAsStream("config.properties")) {
            if (input != null) {
                PROPS.load(input);
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to load config.properties", e);
        }
    }

    // Simple wrapper to hold both the HTTP status code and the JSON response body
    public static class ApiResponse {
        public final int statusCode;
        public final String body;

        public ApiResponse(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body;
        }
    }

    // Reads a service URL or setting from config.properties by key
    public static String getProperty(String key) {
        return PROPS.getProperty(key);
    }

    // URL-encodes one query-string value (spaces, &, ? and so on)
    public static String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    // Reads error.message from the services' one error format, or falls back to the
    // "temporarily unavailable" text (HTML pages, empty bodies, connection errors)
    public static String errorMessage(String body) {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            if (root.has("error") && root.get("error").isJsonObject()) {
                JsonObject err = root.getAsJsonObject("error");
                if (err.has("message") && !err.get("message").isJsonNull()) {
                    return err.get("message").getAsString();
                }
            }
        } catch (Exception ignored) {
        }
        return UNAVAILABLE_MESSAGE;
    }

    // True when the appointment JSON (from GET /api/appointments/{id}) belongs to this patient.
    // Stops one logged-in patient from cancelling or moving another patient's appointment.
    public static boolean isOwnedBy(String appointmentJson, int patientId) {
        try {
            JsonObject root = JsonParser.parseString(appointmentJson).getAsJsonObject();
            return root.get("patient_id").getAsInt() == patientId;
        } catch (Exception e) {
            return false;
        }
    }

    // Sends a GET request to the given URL
    public static ApiResponse get(String url) {
        return send(url, "GET", null);
    }

    // Sends a POST request with a JSON body to the given URL
    public static ApiResponse postJson(String url, String jsonBody) {
        return send(url, "POST", jsonBody);
    }

    // Sends a PUT request with a JSON body to the given URL
    public static ApiResponse putJson(String url, String jsonBody) {
        return send(url, "PUT", jsonBody);
    }

    // Builds and executes the request. It never throws: if the microservice is down,
    // times out, or the URL is invalid, the caller gets a 503 with the standard error body.
    private static ApiResponse send(String url, String method, String jsonBody) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(REQUEST_TIMEOUT);
            if (jsonBody == null) {
                builder.GET();
            } else {
                builder.header("Content-Type", "application/json");
                builder.method(method, HttpRequest.BodyPublishers.ofString(jsonBody));
            }
            HttpResponse<String> response = CLIENT.send(
                    builder.build(), HttpResponse.BodyHandlers.ofString());
            return new ApiResponse(response.statusCode(), response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return unavailable();
        } catch (Exception e) {
            return unavailable();
        }
    }

    private static ApiResponse unavailable() {
        return new ApiResponse(503,
                "{\"error\":{\"code\":\"SERVICE_UNAVAILABLE\",\"message\":\"" + UNAVAILABLE_MESSAGE + "\"}}");
    }
}
