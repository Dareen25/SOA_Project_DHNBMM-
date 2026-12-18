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

// Confirms a booking: POST /book calls POST /api/appointments/book on the Appointment Service
@WebServlet("/book")
public class BookServlet extends HttpServlet {

    // GET /book?doctor_id=..&slot_id=.. is the old booking link: the price page is /quote
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String doctorId = req.getParameter("doctor_id");
        String slotId = req.getParameter("slot_id");
        if (doctorId != null && slotId != null) {
            resp.sendRedirect(req.getContextPath() + "/quote?doctor_id=" + ApiClient.encode(doctorId.trim())
                    + "&slot_id=" + ApiClient.encode(slotId.trim()));
        } else {
            resp.sendRedirect(req.getContextPath() + "/doctors");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");

        // Authenticated patient_id from the HTTP session
        HttpSession session = req.getSession(false);
        Integer patientId = (session != null) ? (Integer) session.getAttribute("patient_id") : null;

        int doctorId;
        int slotId;
        try {
            doctorId = Integer.parseInt(req.getParameter("doctor_id").trim());
            slotId = Integer.parseInt(req.getParameter("slot_id").trim());
        } catch (RuntimeException e) {   // missing or not a number: no stack trace for the user
            showError(req, resp, "Please choose a doctor and a free slot first.");
            return;
        }
        if (patientId == null || doctorId <= 0 || slotId <= 0) {
            showError(req, resp, "Please choose a doctor and a free slot first.");
            return;
        }
        String reason = req.getParameter("reason");

        // JSON built with Gson, never by hand: a reason like  Child's "cough"  stays valid
        JsonObject body = new JsonObject();
        body.addProperty("patient_id", patientId);
        body.addProperty("doctor_id", doctorId);
        body.addProperty("slot_id", slotId);
        body.addProperty("reason", reason == null ? "" : reason.trim());

        String baseUrl = ApiClient.getProperty("service.appointment.url");
        ApiClient.ApiResponse apiResp = ApiClient.postJson(baseUrl + "/api/appointments/book", body.toString());

        // 201 -> confirmation.jsp ; any 4xx / 5xx -> error.jsp with the service's message
        if (apiResp.statusCode != 200 && apiResp.statusCode != 201) {
            showError(req, resp, ApiClient.errorMessage(apiResp.body));
            return;
        }

        try {
            JsonObject json = JsonParser.parseString(apiResp.body).getAsJsonObject();
            req.setAttribute("appointmentId", text(json, "appointment_id"));
            req.setAttribute("status", text(json, "status"));
            req.setAttribute("notification", text(json, "notification"));

            if (json.has("doctor") && json.get("doctor").isJsonObject()) {
                JsonObject doctor = json.getAsJsonObject("doctor");
                req.setAttribute("doctorName", text(doctor, "name"));
                req.setAttribute("room", text(doctor, "room"));
            }
            if (json.has("slot") && json.get("slot").isJsonObject()) {
                JsonObject slot = json.getAsJsonObject("slot");
                req.setAttribute("slotDate", text(slot, "slot_date"));
                req.setAttribute("startTime", text(slot, "start_time"));
            }
            if (json.has("invoice") && json.get("invoice").isJsonObject()) {
                JsonObject invoice = json.getAsJsonObject("invoice");
                req.setAttribute("totalFormatted", Html.money(invoice.get("total").getAsDouble()));
            }
        } catch (RuntimeException e) {
            // The booking itself succeeded; do not show an error for a display problem
            req.setAttribute("appointmentId", "see My appointments");
        }

        req.getRequestDispatcher("/WEB-INF/confirmation.jsp").forward(req, resp);
    }

    private String text(JsonObject obj, String key) {
        return (obj.has(key) && !obj.get(key).isJsonNull()) ? obj.get(key).getAsString() : "";
    }

    private void showError(HttpServletRequest req, HttpServletResponse resp, String message)
            throws ServletException, IOException {
        req.setAttribute("errorMessage", message);
        req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
    }
}
