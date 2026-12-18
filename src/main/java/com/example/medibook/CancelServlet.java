package com.example.medibook;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;

// Handles appointment cancellation requests submitted from my-appointments.jsp
@WebServlet("/cancel")
public class CancelServlet extends HttpServlet {

    // Processes POST requests to cancel a confirmed appointment
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");

        HttpSession session = req.getSession(false);
        Integer patientId = (session != null) ? (Integer) session.getAttribute("patient_id") : null;

        // Only digits are allowed: the value is placed inside a URL path
        String appointmentId = req.getParameter("appointment_id");
        if (patientId == null || appointmentId == null || !appointmentId.trim().matches("[0-9]{1,9}")) {
            showError(req, resp, "Missing or invalid appointment ID.");
            return;
        }
        appointmentId = appointmentId.trim();

        String baseUrl = ApiClient.getProperty("service.appointment.url");

        // A patient may only cancel his or her own appointment
        ApiClient.ApiResponse found = ApiClient.get(baseUrl + "/api/appointments/" + appointmentId);
        if (found.statusCode != 200) {
            showError(req, resp, ApiClient.errorMessage(found.body));
            return;
        }
        if (!ApiClient.isOwnedBy(found.body, patientId)) {
            showError(req, resp, "Appointment " + appointmentId + " not found");
            return;
        }

        // Call Appointment Service to cancel the appointment
        ApiClient.ApiResponse apiResp = ApiClient.putJson(
                baseUrl + "/api/appointments/" + appointmentId + "/cancel", "{}");

        if (apiResp.statusCode == 200 || apiResp.statusCode == 204) {
            // Redirect back to appointments list so updated status appears
            resp.sendRedirect(req.getContextPath() + "/my-appointments");
        } else {
            showError(req, resp, ApiClient.errorMessage(apiResp.body));
        }
    }

    private void showError(HttpServletRequest req, HttpServletResponse resp, String message)
            throws ServletException, IOException {
        req.setAttribute("errorMessage", message);
        req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
    }
}
