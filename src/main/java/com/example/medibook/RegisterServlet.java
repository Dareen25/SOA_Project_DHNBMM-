package com.example.medibook;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

// Handles new patient registration at /register
@WebServlet("/register")
public class RegisterServlet extends HttpServlet {
    private final Gson gson = new Gson();

    // GET: displays the registration form
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/register.jsp").forward(req, resp);
    }

    // POST: sends registration data to Patient Service
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        // 1. Read form inputs
        String name = req.getParameter("name");
        String email = req.getParameter("email");
        String password = req.getParameter("password");
        String phone = req.getParameter("phone");

        // 2. Build JSON map (phone is optional)
        Map<String, Object> bodyMap = new HashMap<>();
        bodyMap.put("name", name);
        bodyMap.put("email", email);
        bodyMap.put("password", password);
        if (phone != null && !phone.isBlank()) {
            bodyMap.put("phone", phone);
        }

        // 3. Call Patient Service (/api/patients/register)
        String baseUrl = ApiClient.getProperty("service.patient.url");
        String payload = gson.toJson(bodyMap);
        ApiClient.ApiResponse apiResp = ApiClient.postJson(baseUrl + "/api/patients/register", payload);

        // 4. If created (200 or 201), redirect to login page
        if (apiResp.statusCode == 200 || apiResp.statusCode == 201) {
            resp.sendRedirect(req.getContextPath() + "/login");
        } else {
            // 5. On error, show friendly message on error.jsp
            String message = extractErrorMessage(apiResp.body);
            req.setAttribute("errorMessage", message);
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
        }
    }

    // Helper method to extract error message from JSON response
    private String extractErrorMessage(String body) {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            if (root.has("error") && root.getAsJsonObject("error").has("message")) {
                return root.getAsJsonObject("error").get("message").getAsString();
            }
        } catch (Exception ignored) { }
        return "This service is temporarily unavailable, please try again";
    }
}