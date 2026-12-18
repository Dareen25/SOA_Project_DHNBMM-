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

// Handles patient login requests at /login
@WebServlet("/login")
public class LoginServlet extends HttpServlet {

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
        req.setCharacterEncoding("UTF-8");

        // 1. Read form inputs (a missing field is an error message, never a stack trace)
        String email = req.getParameter("email");
        String password = req.getParameter("password");
        if (email == null || email.isBlank() || password == null || password.isEmpty()) {
            req.setAttribute("errorMessage", "Email and password are required.");
            req.getRequestDispatcher("/WEB-INF/login.jsp").forward(req, resp);
            return;
        }

        // 2. Build the JSON payload with Gson (never by hand) and call Patient Service
        JsonObject payload = new JsonObject();
        payload.addProperty("email", email.trim());
        payload.addProperty("password", password);
        String baseUrl = ApiClient.getProperty("service.patient.url");
        ApiClient.ApiResponse apiResp = ApiClient.postJson(baseUrl + "/api/patients/login", payload.toString());

        // 3. If login succeeds (200 OK), save patient info in session and redirect
        if (apiResp.statusCode == 200) {
            try {
                JsonObject json = JsonParser.parseString(apiResp.body).getAsJsonObject();
                int patientId = json.get("patient_id").getAsInt();

                // Start a fresh session so an old session id cannot be reused
                HttpSession old = req.getSession(false);
                if (old != null) {
                    old.invalidate();
                }
                HttpSession session = req.getSession(true);
                session.setAttribute("patient_id", patientId);
                if (json.has("name") && !json.get("name").isJsonNull()) {
                    session.setAttribute("patient_name", json.get("name").getAsString());
                }
                resp.sendRedirect(req.getContextPath() + "/doctors");
            } catch (RuntimeException e) {
                req.setAttribute("errorMessage", ApiClient.UNAVAILABLE_MESSAGE);
                req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
            }
        } else {
            // 4xx (wrong email or password) and 5xx / 503: error.jsp with the service's message
            req.setAttribute("errorMessage", ApiClient.errorMessage(apiResp.body));
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
        }
    }
}
