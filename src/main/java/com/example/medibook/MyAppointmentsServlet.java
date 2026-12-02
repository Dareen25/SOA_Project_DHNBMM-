package com.example.medibook;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Displays the logged-in patient's appointments at /my-appointments
@WebServlet("/my-appointments")
public class MyAppointmentsServlet extends HttpServlet {

    // Handles GET requests to fetch and display patient appointments
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        // Read logged-in patient_id from session
        HttpSession session = req.getSession(false);
        Integer patientId = (session != null) ? (Integer) session.getAttribute("patient_id") : null;

        if (patientId == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        // Call Patient Service to get patient profile and appointments list
        String baseUrl = ApiClient.getProperty("service.patient.url");
        ApiClient.ApiResponse apiResp = ApiClient.get(baseUrl + "/api/patients/" + patientId + "/appointments");

        if (apiResp.statusCode == 200) {
            List appointments = new ArrayList();
            try {
                JsonObject root = JsonParser.parseString(apiResp.body).getAsJsonObject();

                // Optional patient info if returned by Patient Service
                if (root.has("completed_visits") && !root.get("completed_visits").isJsonNull()) {
                    req.setAttribute("completedVisits", root.get("completed_visits").getAsInt());
                }
                if (root.has("insurance_plan_code") && !root.get("insurance_plan_code").isJsonNull()) {
                    req.setAttribute("insurancePlanCode", root.get("insurance_plan_code").getAsString());
                }

                // Extract appointments array if present
                if (root.has("appointments") && root.get("appointments").isJsonArray()) {
                    JsonArray arr = root.getAsJsonArray("appointments");
                    for (JsonElement elem : arr) {
                        if (elem.isJsonObject()) {
                            JsonObject item = elem.getAsJsonObject();
                            Map row = new HashMap();
                            row.put("appointment_id", getAsStringSafe(item, "appointment_id"));
                            row.put("doctor_name", getAsStringSafe(item, "doctor_name"));
                            row.put("slot_date", getAsStringSafe(item, "slot_date"));
                            row.put("start_time", getAsStringSafe(item, "start_time"));
                            row.put("reason", getAsStringSafe(item, "reason"));
                            row.put("status", getAsStringSafe(item, "status"));
                            appointments.add(row);
                        }
                    }
                }
            } catch (Exception ignored) {
            }

            req.setAttribute("appointments", appointments);
            req.getRequestDispatcher("/WEB-INF/my-appointments.jsp").forward(req, resp);
        } else {
            // Forward error message to error.jsp on non-200 response or 503
            String message = extractErrorMessage(apiResp.body);
            req.setAttribute("errorMessage", message);
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
        }
    }

    // Safely reads a JSON field as String even if missing or null
    private String getAsStringSafe(JsonObject obj, String key) {
        if (obj != null && obj.has(key) && !obj.get(key).isJsonNull()) {
            return obj.get(key).getAsString();
        }
        return "";
    }

    // Extracts error.message from JSON error body or returns default unavailable message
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