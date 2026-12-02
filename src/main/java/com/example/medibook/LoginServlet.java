package com.example.medibook;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Map;

// Handles patient login requests at /login
@WebServlet("/login")
public class LoginServlet extends HttpServlet {
    private final Gson gson = new Gson();

    // GET: displays the login page
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/login.jsp").forward(req, resp);
    }

    // POST: sends credentials to Patient Service and creates a session on success
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        // 1. Read form inputs
        String email = req.getParameter("email");
        String password = req.getParameter("password");

        // 2. Build JSON payload and call Patient Service (/api/patients/login)
        String baseUrl = ApiClient.getProperty("service.patient.url");
        String payload = gson.toJson(Map.of("email", email, "password", password));
        ApiClient.ApiResponse apiResp = ApiClient.postJson(baseUrl + "/api/patients/login", payload);

        // 3. If login succeeds (200 OK), save patient info in session and redirect
        if (apiResp.statusCode == 200) {
            JsonObject json = JsonParser.parseString(apiResp.body).getAsJsonObject();
            int patientId = json.get("patient_id").getAsInt();

            HttpSession session = req.getSession(true); // Create new session
            session.setAttribute("patient_id", patientId);
            if (json.has("name") && !json.get("name").isJsonNull()) {
                session.setAttribute("patient_name", json.get("name").getAsString());
            }

            resp.sendRedirect(req.getContextPath() + "/doctors");
        } else {
            // 4. On error (4xx/5xx/503), extract error message and show error.jsp
            String message = extractErrorMessage(apiResp.body);
            req.setAttribute("errorMessage", message);
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
        }
    }

    // Helper method to parse the error message from the microservice JSON response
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