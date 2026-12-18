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

// Step before booking: shows the booking summary and the price breakdown (Billing "quote").
// slots.jsp links here: /quote?doctor_id=1&slot_id=2. Nothing is saved by a quote.
@WebServlet("/quote")
public class QuoteServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        showQuote(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        showQuote(req, resp);
    }

    private void showQuote(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");

        // The logged-in patient comes from the session (AuthFilter guarantees it exists)
        HttpSession session = req.getSession(false);
        Integer patientId = (session != null) ? (Integer) session.getAttribute("patient_id") : null;

        Integer doctorId = positiveInt(req.getParameter("doctor_id"));
        Integer slotId = positiveInt(req.getParameter("slot_id"));
        if (patientId == null || doctorId == null || slotId == null) {
            showError(req, resp, "Please choose a doctor and a free slot first.");
            return;
        }

        String doctorBase = ApiClient.getProperty("service.doctor.url");

        // 1. The slot (date and time) and the doctor (name and room) for the summary
        ApiClient.ApiResponse slotResp = ApiClient.get(doctorBase + "/api/slots/" + slotId);
        if (slotResp.statusCode != 200) {
            showError(req, resp, ApiClient.errorMessage(slotResp.body));
            return;
        }
        ApiClient.ApiResponse doctorResp = ApiClient.get(doctorBase + "/api/doctors/" + doctorId);
        if (doctorResp.statusCode != 200) {
            showError(req, resp, ApiClient.errorMessage(doctorResp.body));
            return;
        }

        JsonObject slot;
        JsonObject doctor;
        try {
            slot = JsonParser.parseString(slotResp.body).getAsJsonObject();
            doctor = JsonParser.parseString(doctorResp.body).getAsJsonObject();
        } catch (RuntimeException e) {
            showError(req, resp, ApiClient.UNAVAILABLE_MESSAGE);
            return;
        }
        if (slot.get("doctor_id").getAsInt() != doctorId) {
            showError(req, resp, "This slot does not belong to the chosen doctor.");
            return;
        }
        if (!"AVAILABLE".equals(slot.get("status").getAsString())) {
            showError(req, resp, "Slot " + slotId + " is already booked. Please choose another time.");
            return;
        }

        // 2. The price: Billing wants numbers (not text) for patient_id and doctor_id
        JsonObject payload = new JsonObject();
        payload.addProperty("patient_id", patientId);
        payload.addProperty("doctor_id", doctorId);
        String billingBase = ApiClient.getProperty("service.billing.url");
        ApiClient.ApiResponse quoteResp = ApiClient.postJson(billingBase + "/api/billing/quote", payload.toString());
        if (quoteResp.statusCode != 200) {
            showError(req, resp, ApiClient.errorMessage(quoteResp.body));
            return;
        }

        try {
            JsonObject quote = JsonParser.parseString(quoteResp.body).getAsJsonObject();
            req.setAttribute("doctorId", doctorId);
            req.setAttribute("slotId", slotId);
            req.setAttribute("doctorName", text(doctor, "name"));
            req.setAttribute("doctorSpecialty", text(doctor, "specialty"));
            req.setAttribute("doctorRoom", text(doctor, "room"));
            req.setAttribute("slotDate", text(slot, "slot_date"));
            req.setAttribute("startTime", text(slot, "start_time"));
            req.setAttribute("insurancePlan", quote.get("insurance_plan").isJsonNull()
                    ? "none" : quote.get("insurance_plan").getAsString());
            req.setAttribute("consultationFee", Html.money(quote.get("consultation_fee").getAsDouble()));
            req.setAttribute("loyaltyDiscount", Html.money(quote.get("loyalty_discount").getAsDouble()));
            req.setAttribute("insuranceCovered", Html.money(quote.get("insurance_covered").getAsDouble()));
            req.setAttribute("bookingFee", Html.money(quote.get("booking_fee").getAsDouble()));
            req.setAttribute("quoteTotal", Html.money(quote.get("total").getAsDouble()));
        } catch (RuntimeException e) {
            showError(req, resp, "The billing service sent an unexpected reply, please try again");
            return;
        }

        req.getRequestDispatcher("/WEB-INF/book.jsp").forward(req, resp);
    }

    // "12" -> 12; anything else (empty, text, zero, negative) -> null
    private Integer positiveInt(String value) {
        try {
            int n = Integer.parseInt(value == null ? "" : value.trim());
            return n > 0 ? n : null;
        } catch (NumberFormatException e) {
            return null;
        }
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
