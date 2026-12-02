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
import java.util.HashMap;
import java.util.Map;

@WebServlet("/book")
public class BookServlet extends HttpServlet {
    // Gson instance for converting Java objects to JSON payloads
    private final Gson gson = new Gson();

    // Handles GET requests to render the booking form and pass optional doctor_id / slot_id
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String doctorId = req.getParameter("doctor_id");
        String slotId = req.getParameter("slot_id");

        if (doctorId != null && !doctorId.isBlank()) {
            req.setAttribute("doctorId", doctorId);
        }
        if (slotId != null && !slotId.isBlank()) {
            req.setAttribute("slotId", slotId);
        }

        req.getRequestDispatcher("/WEB-INF/book.jsp").forward(req, resp);
    }

    // Handles POST requests to book an appointment via POST /api/appointments/book
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        // Retrieve authenticated patient_id from HTTP session
        HttpSession session = req.getSession(false);
        Integer patientId = (session != null) ? (Integer) session.getAttribute("patient_id") : null;

        // Read booking parameters submitted from book.jsp
        String doctorIdStr = req.getParameter("doctor_id");
        String slotIdStr = req.getParameter("slot_id");
        String reason = req.getParameter("reason");

        // Build JSON payload with patient_id, doctor_id, slot_id, and reason
        Map<String, Object> bodyMap = new HashMap<>();
        bodyMap.put("patient_id", patientId);
        if (doctorIdStr != null && !doctorIdStr.isBlank()) {
            bodyMap.put("doctor_id", Integer.parseInt(doctorIdStr.trim()));
        }
        if (slotIdStr != null && !slotIdStr.isBlank()) {
            bodyMap.put("slot_id", Integer.parseInt(slotIdStr.trim()));
        }
        bodyMap.put("reason", (reason != null) ? reason.trim() : "");

        // Send POST request to Appointment Service
        String baseUrl = ApiClient.getProperty("service.appointment.url");
        String payload = gson.toJson(bodyMap);
        ApiClient.ApiResponse apiResp = ApiClient.postJson(baseUrl + "/api/appointments/book", payload);

        // Route to confirmation.jsp on 200/201, or error.jsp on failure
        if (apiResp.statusCode == 200 || apiResp.statusCode == 201) {
            req.setAttribute("confirmationRaw", apiResp.body);
            try {
                JsonObject json = JsonParser.parseString(apiResp.body).getAsJsonObject();

                if (json.has("appointment_id") && !json.get("appointment_id").isJsonNull()) {
                    req.setAttribute("appointmentId", json.get("appointment_id").getAsString());
                }
                if (json.has("status") && !json.get("status").isJsonNull()) {
                    req.setAttribute("status", json.get("status").getAsString());
                }
                if (json.has("notification") && !json.get("notification").isJsonNull()) {
                    req.setAttribute("notification", json.get("notification").getAsString());
                }

                // Extract doctor fields (name, room)
                if (json.has("doctor") && json.get("doctor").isJsonObject()) {
                    JsonObject doctor = json.getAsJsonObject("doctor");
                    if (doctor.has("name") && !doctor.get("name").isJsonNull()) {
                        req.setAttribute("doctorName", doctor.get("name").getAsString());
                    }
                    if (doctor.has("room") && !doctor.get("room").isJsonNull()) {
                        req.setAttribute("room", doctor.get("room").getAsString());
                    }
                }

                // Extract slot fields (slot_date, start_time)
                if (json.has("slot") && json.get("slot").isJsonObject()) {
                    JsonObject slot = json.getAsJsonObject("slot");
                    if (slot.has("slot_date") && !slot.get("slot_date").isJsonNull()) {
                        req.setAttribute("slotDate", slot.get("slot_date").getAsString());
                    }
                    if (slot.has("start_time") && !slot.get("start_time").isJsonNull()) {
                        req.setAttribute("startTime", slot.get("start_time").getAsString());
                    }
                }

                // Extract invoice total formatted to 2 decimal places with EGP
                if (json.has("invoice") && json.get("invoice").isJsonObject()) {
                    JsonObject invoice = json.getAsJsonObject("invoice");
                    if (invoice.has("total") && !invoice.get("total").isJsonNull()) {
                        double total = invoice.get("total").getAsDouble();
                        req.setAttribute("totalFormatted", String.format("%.2f EGP", total));
                    }
                }
            } catch (Exception ignored) { }

            req.getRequestDispatcher("/WEB-INF/confirmation.jsp").forward(req, resp);
        } else {
            // Forward error message to error.jsp
            String message = extractErrorMessage(apiResp.body);
            req.setAttribute("errorMessage", message);
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
        }
    }

    // Extracts error.message from JSON error response or falls back to default message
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