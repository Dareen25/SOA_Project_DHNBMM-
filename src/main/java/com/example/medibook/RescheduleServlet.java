package com.example.medibook;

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

// F2 (optional bonus): move a CONFIRMED appointment to another free slot of the SAME doctor.
//   GET  /reschedule?appointment_id=15   shows the doctor's free slots
//   POST /reschedule                      calls PUT /api/appointments/{id}/reschedule
@WebServlet("/reschedule")
public class RescheduleServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        Integer patientId = patientIdOf(req);
        String appointmentId = validId(req.getParameter("appointment_id"));
        if (patientId == null || appointmentId == null) {
            showError(req, resp, "Missing or invalid appointment ID.");
            return;
        }

        String appointmentBase = ApiClient.getProperty("service.appointment.url");
        String doctorBase = ApiClient.getProperty("service.doctor.url");

        ApiClient.ApiResponse found = ApiClient.get(appointmentBase + "/api/appointments/" + appointmentId);
        if (found.statusCode != 200) {
            showError(req, resp, ApiClient.errorMessage(found.body));
            return;
        }
        if (!ApiClient.isOwnedBy(found.body, patientId)) {
            showError(req, resp, "Appointment " + appointmentId + " not found");
            return;
        }

        try {
            JsonObject appointment = JsonParser.parseString(found.body).getAsJsonObject();
            if (!"CONFIRMED".equals(appointment.get("status").getAsString())) {
                showError(req, resp, "Only confirmed appointments can be rescheduled.");
                return;
            }
            int doctorId = appointment.get("doctor_id").getAsInt();
            int currentSlotId = appointment.get("slot_id").getAsInt();

            ApiClient.ApiResponse doctorResp = ApiClient.get(doctorBase + "/api/doctors/" + doctorId);
            if (doctorResp.statusCode != 200) {
                showError(req, resp, ApiClient.errorMessage(doctorResp.body));
                return;
            }
            ApiClient.ApiResponse slotsResp = ApiClient.get(doctorBase + "/api/doctors/" + doctorId + "/slots");
            if (slotsResp.statusCode != 200) {
                showError(req, resp, ApiClient.errorMessage(slotsResp.body));
                return;
            }

            List<Map<String, String>> slots = new ArrayList<>();
            for (JsonElement elem : JsonParser.parseString(slotsResp.body).getAsJsonArray()) {
                JsonObject item = elem.getAsJsonObject();
                if (item.get("slot_id").getAsInt() == currentSlotId) {
                    continue;   // the slot the patient already has
                }
                Map<String, String> row = new HashMap<>();
                row.put("slot_id", item.get("slot_id").getAsString());
                row.put("slot_date", item.get("slot_date").getAsString());
                row.put("start_time", item.get("start_time").getAsString());
                slots.add(row);
            }

            JsonObject doctor = JsonParser.parseString(doctorResp.body).getAsJsonObject();
            req.setAttribute("appointmentId", appointmentId);
            req.setAttribute("doctorName", doctor.get("name").getAsString());
            req.setAttribute("slots", slots);
        } catch (RuntimeException e) {
            showError(req, resp, "The service sent an unexpected reply, please try again");
            return;
        }
        req.getRequestDispatcher("/WEB-INF/reschedule.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        Integer patientId = patientIdOf(req);
        String appointmentId = validId(req.getParameter("appointment_id"));
        String newSlotId = validId(req.getParameter("new_slot_id"));
        if (patientId == null || appointmentId == null || newSlotId == null) {
            showError(req, resp, "Please choose a new time slot.");
            return;
        }

        String baseUrl = ApiClient.getProperty("service.appointment.url");
        ApiClient.ApiResponse found = ApiClient.get(baseUrl + "/api/appointments/" + appointmentId);
        if (found.statusCode != 200) {
            showError(req, resp, ApiClient.errorMessage(found.body));
            return;
        }
        if (!ApiClient.isOwnedBy(found.body, patientId)) {
            showError(req, resp, "Appointment " + appointmentId + " not found");
            return;
        }

        JsonObject body = new JsonObject();
        body.addProperty("new_slot_id", Integer.parseInt(newSlotId));
        ApiClient.ApiResponse apiResp = ApiClient.putJson(
                baseUrl + "/api/appointments/" + appointmentId + "/reschedule", body.toString());

        if (apiResp.statusCode == 200) {
            resp.sendRedirect(req.getContextPath() + "/my-appointments");
        } else {
            showError(req, resp, ApiClient.errorMessage(apiResp.body));
        }
    }

    private Integer patientIdOf(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        return (session != null) ? (Integer) session.getAttribute("patient_id") : null;
    }

    // Digits only (the value goes into a URL path); null when invalid
    private String validId(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        return v.matches("[0-9]{1,9}") && Integer.parseInt(v) > 0 ? v : null;
    }

    private void showError(HttpServletRequest req, HttpServletResponse resp, String message)
            throws ServletException, IOException {
        req.setAttribute("errorMessage", message);
        req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
    }
}
