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
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

@WebServlet("/doctors")
public class DoctorServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        // Not logged in: go to the login page
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("patient_id") == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        String specialty = req.getParameter("specialty");
        specialty = (specialty == null) ? "" : specialty.trim();
        String baseUrl = ApiClient.getProperty("service.doctor.url");

        ApiClient.ApiResponse allResp = ApiClient.get(baseUrl + "/api/doctors");
        if (allResp.statusCode != 200) {
            showError(req, resp, extractErrorMessage(allResp.body));
            return;
        }

        ApiClient.ApiResponse shownResp = allResp;
        if (!specialty.isEmpty()) {
            shownResp = ApiClient.get(baseUrl + "/api/doctors?specialty="
                    + URLEncoder.encode(specialty, StandardCharsets.UTF_8));
            if (shownResp.statusCode != 200) {
                showError(req, resp, extractErrorMessage(shownResp.body));
                return;
            }
        }

        TreeSet<String> specialties = new TreeSet<>();
        List<Map<String, String>> doctors = new ArrayList<>();
        try {
            for (JsonElement elem : JsonParser.parseString(allResp.body).getAsJsonArray()) {
                specialties.add(getAsStringSafe(elem.getAsJsonObject(), "specialty"));
            }
            for (JsonElement elem : JsonParser.parseString(shownResp.body).getAsJsonArray()) {
                JsonObject item = elem.getAsJsonObject();
                Map<String, String> row = new HashMap<>();
                row.put("doctor_id", getAsStringSafe(item, "doctor_id"));
                row.put("name", getAsStringSafe(item, "name"));
                row.put("specialty", getAsStringSafe(item, "specialty"));
                row.put("room", getAsStringSafe(item, "room"));
                row.put("fee", Html.money(item.get("consultation_fee").getAsDouble()));
                doctors.add(row);
            }
        } catch (Exception e) {
            showError(req, resp, "The doctor service sent an unexpected reply, please try again");
            return;
        }

        req.setAttribute("doctors", doctors);
        req.setAttribute("specialties", specialties);
        req.setAttribute("selectedSpecialty", specialty);
        req.getRequestDispatcher("/WEB-INF/index.jsp").forward(req, resp);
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
