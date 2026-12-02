package com.example.medibook;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

// Handles appointment cancellation requests submitted from my-appointments.jsp
@WebServlet("/cancel")
public class CancelServlet extends HttpServlet {

    // Processes POST requests to cancel a confirmed appointment
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");

        String appointmentId = req.getParameter("appointment_id");
        if (appointmentId == null || appointmentId.trim().isEmpty()) {
            req.setAttribute("errorMessage", "Missing appointment ID.");
            req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
            return;
        }

        // Call Appointment Service to cancel the appointment
        String baseUrl = ApiClient.getProperty("service.appointment.url");
        String url = baseUrl + "/api/appointments/" + appointmentId.trim() + "/cancel";
        ApiClient.ApiResponse apiResp = ApiClient.putJson(url, "");

        if (apiResp.statusCode == 200 || apiResp.statusCode == 204) {
            // Redirect back to appointments list so updated status appears
            resp.sendRedirect(req.getContextPath() + "/my-appointments");
        } else {
            // Forward error message to error.jsp on failure or 503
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
}