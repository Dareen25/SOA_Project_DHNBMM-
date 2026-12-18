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

// Requests a price breakdown quote from the Billing service before booking
@WebServlet("/quote")
public class QuoteServlet extends HttpServlet {

    // Handles POST requests with doctor/slot/patient details to calculate price quote
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");

        String doctorId = trimOrEmpty(req.getParameter("doctor_id"));
        // Explanation: Billing.quote needs the authenticated patient and doctor only;
        // adding slot_id would make a valid quote request violate the API contract.
        HttpSession session = req.getSession(false);
        Integer patientId = (session != null)
                ? (Integer) session.getAttribute("patient_id")
                : null;

        if (doctorId.isEmpty() || patientId == null) {
            req.setAttribute("errorMessage", "Doctor and authenticated patient are required to calculate a quote.");
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
            return;
        }

        // Build JSON payload for Billing service quote endpoint
        JsonObject payload = new JsonObject();
        payload.addProperty("patient_id", patientId);
        try {
            payload.addProperty("doctor_id", Integer.parseInt(doctorId));
        } catch (NumberFormatException e) {
            req.setAttribute("errorMessage", "Doctor ID must be a positive integer.");
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
            return;
        }

        // Send POST request using existing ApiClient.postJson
        String billingBaseUrl = ApiClient.getProperty("service.billing.url");
        ApiClient.ApiResponse apiResp = ApiClient.postJson(billingBaseUrl + "/api/billing/quote", payload.toString());

        if (apiResp.statusCode == 200) {
            try {
                JsonObject root = JsonParser.parseString(apiResp.body).getAsJsonObject();
                // Explanation: Billing.quote returns the assignment field names; mapping
                // them directly prevents the page from showing empty or wrong totals.
                req.setAttribute("consultationFee", formatMoney(root, "consultation_fee"));
                req.setAttribute("loyaltyDiscount", formatMoney(root, "loyalty_discount"));
                req.setAttribute("insuranceCovered", formatMoney(root, "insurance_covered"));
                req.setAttribute("bookingFee", formatMoney(root, "booking_fee"));
                req.setAttribute("quoteTotal", formatMoney(root, "total"));
                req.setAttribute("doctorId", doctorId);
            } catch (Exception ignored) {
                req.setAttribute("errorMessage",
                        "The billing service sent an unexpected reply, please try again");
                req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
                return;
            }

            req.getRequestDispatcher("/WEB-INF/book.jsp").forward(req, resp);
        } else {
            // Forward standardized error message to error.jsp on failure or 503
            String message = "This service is temporarily unavailable, please try again";
            try {
                JsonObject errObj = JsonParser.parseString(apiResp.body).getAsJsonObject();
                if (errObj.has("error") && errObj.getAsJsonObject("error").has("message")) {
                    message = errObj.getAsJsonObject("error").get("message").getAsString();
                }
            } catch (Exception ignored) {
            }
            req.setAttribute("errorMessage", message);
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
        }
    }

    // Trims null values safely to an empty string
    private String trimOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private String formatMoney(JsonObject root, String field) {
        if (!root.has(field) || root.get(field).isJsonNull()) {
            return "0.00 EGP";
        }
        double value = root.get(field).getAsDouble();
        return String.format(java.util.Locale.US, "%.2f EGP", value);
    }
}