package com.example.medibook;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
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
        String slotId = trimOrEmpty(req.getParameter("slot_id"));
        String patientId = trimOrEmpty(req.getParameter("patient_id"));

        if (doctorId.isEmpty() || slotId.isEmpty()) {
            req.setAttribute("errorMessage", "Doctor and slot are required to calculate a quote.");
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
            return;
        }

        // Build JSON payload for Billing service quote endpoint
        JsonObject payload = new JsonObject();
        payload.addProperty("doctor_id", doctorId);
        payload.addProperty("slot_id", slotId);
        if (!patientId.isEmpty()) {
            payload.addProperty("patient_id", patientId);
        }

        // Send POST request using existing ApiClient.postJson
        String billingBaseUrl = ApiClient.getProperty("service.billing.url");
        ApiClient.ApiResponse apiResp = ApiClient.postJson(billingBaseUrl + "/api/billing/quote", payload.toString());

        if (apiResp.statusCode == 200) {
            try {
                JsonObject root = JsonParser.parseString(apiResp.body).getAsJsonObject();
                if (root.has("base_fee") && !root.get("base_fee").isJsonNull()) {
                    req.setAttribute("baseFee", root.get("base_fee").getAsString());
                }
                if (root.has("discount_amount") && !root.get("discount_amount").isJsonNull()) {
                    req.setAttribute("discountAmount", root.get("discount_amount").getAsString());
                }
                if (root.has("total_amount") && !root.get("total_amount").isJsonNull()) {
                    req.setAttribute("totalAmount", root.get("total_amount").getAsString());
                }
            } catch (Exception ignored) {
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
}