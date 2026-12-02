package com.example.medibook;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Set;

// Handles patient registration requests at /register
@WebServlet("/register")
public class RegisterServlet extends HttpServlet {

    // Allowed insurance plan codes
    private static final Set<String> ALLOWED_PLANS = Set.of("none", "BASIC", "GOLD", "STAFF");

    // Displays the registration page
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/register.jsp").forward(req, resp);
    }

    // Processes registration form submission and calls Patient Service
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");

        String fullName = trimOrEmpty(req.getParameter("full_name"));
        String email = trimOrEmpty(req.getParameter("email"));
        String phone = trimOrEmpty(req.getParameter("phone"));
        String password = req.getParameter("password");
        String planCode = trimOrEmpty(req.getParameter("insurance_plan_code"));

        // Normalize insurance_plan_code to a valid allowed value
        if (!ALLOWED_PLANS.contains(planCode)) {
            planCode = "none";
        }

        // Validate required fields
        if (fullName.isEmpty() || email.isEmpty() || phone.isEmpty() || password == null || password.isEmpty()) {
            req.setAttribute("errorMessage", "Please fill in all required fields.");
            req.getRequestDispatcher("/WEB-INF/register.jsp").forward(req, resp);
            return;
        }

        // Build JSON payload for Patient Service
        JsonObject payload = new JsonObject();
        payload.addProperty("full_name", fullName);
        payload.addProperty("email", email);
        payload.addProperty("phone", phone);
        payload.addProperty("password", password);
        payload.addProperty("insurance_plan_code", planCode);

        String baseUrl = ApiClient.getProperty("service.patient.url");
        ApiClient.ApiResponse apiResp = ApiClient.postJson(baseUrl + "/api/patients/register", payload.toString());

        if (apiResp.statusCode == 200 || apiResp.statusCode == 201) {
            // Store basic session attributes if returned by service
            try {
                JsonObject bodyJson = JsonParser.parseString(apiResp.body).getAsJsonObject();
                HttpSession session = req.getSession(true);
                session.setAttribute("patient_email", email);
                session.setAttribute("patient_name", fullName);
                session.setAttribute("insurance_plan_code", planCode);
                if (bodyJson.has("patient_id") && !bodyJson.get("patient_id").isJsonNull()) {
                    session.setAttribute("patient_id", bodyJson.get("patient_id").getAsInt());
                } else if (bodyJson.has("id") && !bodyJson.get("id").isJsonNull()) {
                    session.setAttribute("patient_id", bodyJson.get("id").getAsInt());
                }
            } catch (Exception ignored) {
            }

            resp.sendRedirect(req.getContextPath() + "/login");
        } else if (apiResp.statusCode == 400 || apiResp.statusCode == 409) {
            // Show validation or duplicate email error back on register.jsp
            req.setAttribute("errorMessage", extractErrorMessage(apiResp.body));
            req.getRequestDispatcher("/WEB-INF/register.jsp").forward(req, resp);
        } else {
            // Forward unexpected or 503 errors to error.jsp
            req.setAttribute("errorMessage", extractErrorMessage(apiResp.body));
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
        }
    }

    // Trims string safely or returns empty string when null
    private String trimOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    // Extracts standardized error.message from JSON response or fallback message
    private String extractErrorMessage(String body) {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            if (root.has("error") && root.getAsJsonObject("error").has("message")) {
                return root.getAsJsonObject("error").get("message").getAsString();
            }
        } catch (Exception ignored) {
        }
        return "This service is temporarily unavailable, please try again";
    }
}