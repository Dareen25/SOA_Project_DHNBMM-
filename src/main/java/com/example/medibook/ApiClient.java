package com.example.medibook;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Properties;

// Helper class to communicate with all Python Flask microservices via REST APIs
public class ApiClient {
    private static final Properties PROPS = new Properties();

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

    // Sends a GET request to the given URL with a 3-second timeout
    public static ApiResponse get(String url) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(3))
                .GET()
                .build();
        return send(request);
    }

    // Sends a POST request with a JSON body to the given URL
    public static ApiResponse postJson(String url, String jsonBody) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(3))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();
        return send(request);
    }

    // Sends a PUT request with a JSON body to the given URL
    public static ApiResponse putJson(String url, String jsonBody) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(3))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();
        return send(request);
    }

    // Executes the HTTP request; returns 503 if the microservice is down or times out
    private static ApiResponse send(HttpRequest request) {
        try {
            HttpResponse<String> response = CLIENT.send(
                    request, HttpResponse.BodyHandlers.ofString()
            );
            return new ApiResponse(response.statusCode(), response.body());
        } catch (Exception e) {
            return new ApiResponse(503,
                    "{\"error\":{\"code\":\"SERVICE_UNAVAILABLE\",\"message\":\"This service is temporarily unavailable, please try again\"}}");
        }
    }
}