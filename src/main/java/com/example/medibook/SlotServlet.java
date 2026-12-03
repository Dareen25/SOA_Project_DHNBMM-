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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@WebServlet("/slots")
public class SlotServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        // Not logged in: go to the login page
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("patient_id") == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        int doctorId;
        try {
            doctorId = Integer.parseInt(req.getParameter("doctor_id").trim());
        } catch (RuntimeException e) {
            doctorId = 0;
        }
        if (doctorId <= 0) {
            showError(req, resp, "Please choose a doctor first");
            return;
        }

        String baseUrl = ApiClient.getProperty("service.doctor.url");

        ApiClient.ApiResponse doctorResp = ApiClient.get(baseUrl + "/api/doctors/" + doctorId);
        if (doctorResp.statusCode != 200) {
            showError(req, resp, extractErrorMessage(doctorResp.body));
            return;
        }

        ApiClient.ApiResponse slotsResp = ApiClient.get(baseUrl + "/api/doctors/" + doctorId + "/slots");
        if (slotsResp.statusCode != 200) {
            showError(req, resp, extractErrorMessage(slotsResp.body));
            return;
        }

        try {
            JsonObject doctor = JsonParser.parseString(doctorResp.body).getAsJsonObject();
            req.setAttribute("doctorId", doctorId);
            req.setAttribute("doctorName", getAsStringSafe(doctor, "name"));
            req.setAttribute("doctorSpecialty", getAsStringSafe(doctor, "specialty"));
            req.setAttribute("doctorRoom", getAsStringSafe(doctor, "room"));
            req.setAttribute("doctorFee", Html.money(doctor.get("consultation_fee").getAsDouble()));

            Map<String, List<Map<String, String>>> slotsByDate = new LinkedHashMap<>();
            for (JsonElement elem : JsonParser.parseString(slotsResp.body).getAsJsonArray()) {
                JsonObject item = elem.getAsJsonObject();
                Map<String, String> row = new HashMap<>();
                row.put("slot_id", getAsStringSafe(item, "slot_id"));
                row.put("start_time", getAsStringSafe(item, "start_time"));
                slotsByDate.computeIfAbsent(getAsStringSafe(item, "slot_date"), k -> new ArrayList<>()).add(row);
            }
            req.setAttribute("slotsByDate", slotsByDate);
        } catch (Exception e) {
            showError(req, resp, "The doctor service sent an unexpected reply, please try again");
            return;
        }

        req.getRequestDispatcher("/WEB-INF/slots.jsp").forward(req, resp);
    }

    private String getAsStringSafe(JsonObject obj, String key) {
        if (obj != null && obj.has(key) && !obj.get(key).isJsonNull()) {
            return obj.get(key).getAsString();
        }
        return "";
    }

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

    private void showError(HttpServletRequest req, HttpServletResponse resp, String message)
            throws ServletException, IOException {
        req.setAttribute("errorMessage", message);
        req.getRequestDispatcher("/WEB-INF/error.jsp").forward(req, resp);
    }
}
