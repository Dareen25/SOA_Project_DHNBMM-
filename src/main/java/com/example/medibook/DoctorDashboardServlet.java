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
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Handles doctor dashboard requests for viewing daily appointments and marking visits completed
@WebServlet("/doctor")
public class DoctorDashboardServlet extends HttpServlet {

    // Handles GET requests to load appointments for a specific doctor and date
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        // Read query parameters from the request URL and normalize null values
        String doctorId = trimOrEmpty(req.getParameter("doctor_id"));
        String date = trimOrEmpty(req.getParameter("date"));

        // Default to today's ISO date when no date filter is supplied
        if (date.isEmpty()) {
            date = LocalDate.now().toString();
        }

        // doctor_id and date are put into a URL: accept only digits and YYYY-MM-DD
        if ((!doctorId.isEmpty() && !doctorId.matches("[0-9]{1,9}"))
                || !date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            req.setAttribute("errorMessage", "Please choose a doctor and a valid date (YYYY-MM-DD).");
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
            return;
        }

        // The doctors for the drop-down (Doctor & Schedule Service)
        List doctors = new ArrayList();
        ApiClient.ApiResponse doctorsResp = ApiClient.get(ApiClient.getProperty("service.doctor.url") + "/api/doctors");
        if (doctorsResp.statusCode != 200) {
            req.setAttribute("errorMessage", extractErrorMessage(doctorsResp.body));
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
            return;
        }
        try {
            for (JsonElement elem : JsonParser.parseString(doctorsResp.body).getAsJsonArray()) {
                JsonObject item = elem.getAsJsonObject();
                Map row = new HashMap();
                row.put("doctor_id", getAsStringSafe(item, "doctor_id"));
                row.put("name", getAsStringSafe(item, "name"));
                row.put("specialty", getAsStringSafe(item, "specialty"));
                doctors.add(row);
            }
        } catch (RuntimeException e) {
            req.setAttribute("errorMessage", "The doctor service sent an unexpected reply, please try again");
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
            return;
        }

        // Hold mapped appointment rows to pass cleanly to doctor.jsp
        List appointments = new ArrayList();

        // Only call the Appointments microservice when a doctor ID is provided
        if (!doctorId.isEmpty()) {
            String baseUrl = ApiClient.getProperty("service.appointment.url");
            String url = baseUrl + "/api/appointments?doctor_id=" + ApiClient.encode(doctorId)
                    + "&date=" + ApiClient.encode(date);

            // Execute HTTP GET request via shared ApiClient helper
            ApiClient.ApiResponse apiResp = ApiClient.get(url);

            if (apiResp.statusCode == 200) {
                try {
                    // Support both wrapped {"appointments": [...]} and top-level [...] JSON arrays
                    JsonElement parsedRoot = JsonParser.parseString(apiResp.body);
                    JsonArray arr = null;
                    if (parsedRoot.isJsonObject()) {
                        JsonObject root = parsedRoot.getAsJsonObject();
                        if (root.has("appointments") && root.get("appointments").isJsonArray()) {
                            arr = root.getAsJsonArray("appointments");
                        }
                    } else if (parsedRoot.isJsonArray()) {
                        arr = parsedRoot.getAsJsonArray();
                    }

                    // Convert each JSON appointment object into a plain Map for JSP rendering
                    if (arr != null) {
                        for (JsonElement elem : arr) {
                            if (elem.isJsonObject()) {
                                JsonObject item = elem.getAsJsonObject();
                                Map row = new HashMap();
                                row.put("appointment_id", getAsStringSafe(item, "appointment_id"));
                                row.put("patient_name", getAsStringSafe(item, "patient_name"));
                                row.put("slot_date", getAsStringSafe(item, "slot_date"));
                                row.put("start_time", getAsStringSafe(item, "start_time"));
                                row.put("reason", getAsStringSafe(item, "reason"));
                                row.put("status", getAsStringSafe(item, "status"));
                                appointments.add(row);
                            }
                        }
                    }
                } catch (Exception ignored) {
                    // Keep valid rows already collected if JSON structure is malformed
                }
            } else {
                // Forward standardized backend error or 503 fallback message to error.jsp
                String message = extractErrorMessage(apiResp.body);
                req.setAttribute("errorMessage", message);
                req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
                return;
            }
        }

        // Attach filter values and appointment list to request scope for doctor.jsp
        req.setAttribute("doctors", doctors);
        req.setAttribute("doctorId", doctorId);
        req.setAttribute("selectedDate", date);
        req.setAttribute("appointments", appointments);
        req.getRequestDispatcher("/WEB-INF/doctor.jsp").forward(req, resp);
    }

    // Handles POST requests when the doctor clicks "Mark completed" on an appointment
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        // Ensure UTF-8 encoding when reading submitted form fields
        req.setCharacterEncoding("UTF-8");

        // Read appointment ID plus active filter values to keep the same view after redirect
        String appointmentId = trimOrEmpty(req.getParameter("appointment_id"));
        String doctorId = trimOrEmpty(req.getParameter("doctor_id"));
        String date = trimOrEmpty(req.getParameter("date"));

        // Stop early and show error.jsp if appointment_id is missing
        if (appointmentId.isEmpty()) {
            req.setAttribute("errorMessage", "Appointment ID is required to mark a visit as completed.");
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
            return;
        }

        // The id is placed inside a URL path: digits only
        if (!appointmentId.matches("[0-9]{1,9}")) {
            req.setAttribute("errorMessage", "Invalid appointment ID.");
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
            return;
        }

        // Build endpoint URL for marking the specific appointment as COMPLETED
        String baseUrl = ApiClient.getProperty("service.appointment.url");
        String url = baseUrl + "/api/appointments/" + appointmentId + "/complete";

        // Send HTTP PUT request with an empty JSON body using ApiClient.putJson
        ApiClient.ApiResponse apiResp = ApiClient.putJson(url, "{}");

        // Redirect back to the filtered doctor dashboard on success (200 or 204)
        if (apiResp.statusCode == 200 || apiResp.statusCode == 204) {
            String redirectUrl = req.getContextPath() + "/doctor";
            StringBuilder query = new StringBuilder();
            if (!doctorId.isEmpty()) {
                query.append("?doctor_id=").append(ApiClient.encode(doctorId));
            }
            if (!date.isEmpty()) {
                query.append(query.length() == 0 ? "?" : "&").append("date=").append(ApiClient.encode(date));
            }
            resp.sendRedirect(redirectUrl + query.toString());
        } else {
            // Forward backend error or 503 fallback message to error.jsp
            String message = extractErrorMessage(apiResp.body);
            req.setAttribute("errorMessage", message);
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
        }
    }

    // Safely reads a string field from a JsonObject without throwing on missing or null values
    private String getAsStringSafe(JsonObject obj, String key) {
        if (obj != null && obj.has(key) && !obj.get(key).isJsonNull()) {
            return obj.get(key).getAsString();
        }
        return "";
    }

    // Extracts nested error.message from JSON responses or falls back to service unavailable text
    private String extractErrorMessage(String body) {
        String fallback = "This service is temporarily unavailable, please try again";
        if (body == null || body.isBlank()) {
            return fallback;
        }
        try {
            JsonObject errObj = JsonParser.parseString(body).getAsJsonObject();
            if (errObj.has("error") && errObj.get("error").isJsonObject()) {
                JsonObject errInner = errObj.getAsJsonObject("error");
                if (errInner.has("message") && !errInner.get("message").isJsonNull()) {
                    return errInner.get("message").getAsString();
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    // Trims null values safely to an empty string
    private String trimOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}