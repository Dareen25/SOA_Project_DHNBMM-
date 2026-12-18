<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List, java.util.Map, com.example.medibook.Html" %>
<%
    String pageTitle = "Doctor dashboard";

    // Current filter values (set by DoctorDashboardServlet)
    String doctorId = (String) request.getAttribute("doctorId");
    if (doctorId == null) {
        doctorId = "";
    }
    String selectedDate = (String) request.getAttribute("selectedDate");
    if (selectedDate == null) {
        selectedDate = "";
    }
    List doctors = (List) request.getAttribute("doctors");
    List appointments = (List) request.getAttribute("appointments");
%>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<div class="container">
    <h1>Doctor dashboard</h1>

    <!-- Pick a doctor and a date to see that day's appointments -->
    <form method="get" action="<%= request.getContextPath() %>/doctor">
        <label for="doctor_id">Doctor</label>
        <select id="doctor_id" name="doctor_id" required>
            <option value="">Choose a doctor</option>
            <%
                if (doctors != null) {
                    for (Object dObj : doctors) {
                        Map d = (Map) dObj;
                        String id = String.valueOf(d.get("doctor_id"));
            %>
            <option value="<%= Html.esc(id) %>"<%= id.equals(doctorId) ? " selected" : "" %>><%= Html.esc(d.get("name")) %> (<%= Html.esc(d.get("specialty")) %>)</option>
            <%
                    }
                }
            %>
        </select>

        <label for="date">Date</label>
        <input type="date" id="date" name="date" value="<%= Html.esc(selectedDate) %>" required>

        <button type="submit">Load appointments</button>
    </form>

    <hr style="margin: 24px 0; border: none; border-top: 1px solid #d7e1e4;">

    <% if (doctorId.isEmpty()) { %>
    <p style="text-align: center;">Choose a doctor and a date above to see the daily appointments.</p>
    <% } else if (appointments == null || appointments.isEmpty()) { %>
    <p style="text-align: center;">No appointments found for this doctor on the selected date.</p>
    <% } else { %>
    <table>
        <thead>
        <tr>
            <th>ID</th><th>Patient</th><th>Date</th><th>Time</th><th>Reason</th><th>Status</th><th>Action</th>
        </tr>
        </thead>
        <tbody>
        <%
            for (Object obj : appointments) {
                Map appt = (Map) obj;
                String apptId = String.valueOf(appt.get("appointment_id"));
                String status = String.valueOf(appt.get("status"));
        %>
        <tr>
            <td><%= Html.esc(apptId) %></td>
            <td><%= Html.esc(appt.get("patient_name")) %></td>
            <td><%= Html.esc(appt.get("slot_date")) %></td>
            <td><%= Html.esc(appt.get("start_time")) %></td>
            <td><%= Html.esc(appt.get("reason")) %></td>
            <td><%= Html.esc(status) %></td>
            <td>
                <% if ("CONFIRMED".equalsIgnoreCase(status)) { %>
                <!-- "Mark completed" calls PUT /api/appointments/{id}/complete -->
                <form method="post" action="<%= request.getContextPath() %>/doctor" style="display:inline;">
                    <input type="hidden" name="appointment_id" value="<%= Html.esc(apptId) %>">
                    <input type="hidden" name="doctor_id" value="<%= Html.esc(doctorId) %>">
                    <input type="hidden" name="date" value="<%= Html.esc(selectedDate) %>">
                    <button type="submit" class="btn-sm">Mark completed</button>
                </form>
                <% } else { %>
                <span>-</span>
                <% } %>
            </td>
        </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
