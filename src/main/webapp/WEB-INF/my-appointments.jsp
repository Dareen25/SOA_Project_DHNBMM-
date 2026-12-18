<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List, java.util.Map, com.example.medibook.Html" %>
<%
    String pageTitle = "My appointments";
    List appointments = (List) request.getAttribute("appointments");
%>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<div class="container">
    <h2>My appointments</h2>

    <%-- Profile part of the Patient Service answer --%>
    <% if (request.getAttribute("insurancePlanCode") != null || request.getAttribute("completedVisits") != null) { %>
    <div style="background-color:#f2f6f7; padding:12px 16px; border-radius:6px; margin-bottom:20px; font-size:14px;">
        <span><strong>Insurance plan:</strong> <%= Html.esc(request.getAttribute("insurancePlanCode") == null ? "none" : request.getAttribute("insurancePlanCode")) %></span>
        <span>&nbsp;|&nbsp;</span>
        <span><strong>Completed visits:</strong> <%= Html.esc(request.getAttribute("completedVisits")) %></span>
    </div>
    <% } %>

    <% if (appointments == null || appointments.isEmpty()) { %>
    <p style="text-align:center;">You have no appointments yet.
        <a href="<%= request.getContextPath() %>/doctors">Book one</a></p>
    <% } else { %>
    <table>
        <thead>
        <tr>
            <th>ID</th><th>Doctor</th><th>Date</th><th>Time</th><th>Reason</th><th>Status</th><th>Action</th>
        </tr>
        </thead>
        <tbody>
        <%
            for (Object obj : appointments) {
                Map appt = (Map) obj;
                String apptId = String.valueOf(appt.get("appointment_id"));
                boolean confirmed = "CONFIRMED".equalsIgnoreCase(String.valueOf(appt.get("status")));
        %>
        <tr>
            <td><%= Html.esc(apptId) %></td>
            <td><%= Html.esc(appt.get("doctor_name")) %></td>
            <td><%= Html.esc(appt.get("slot_date")) %></td>
            <td><%= Html.esc(appt.get("start_time")) %></td>
            <td><%= Html.esc(appt.get("reason")) %></td>
            <td><%= Html.esc(appt.get("status")) %></td>
            <td>
                <% if (confirmed) { %>
                <!-- Reschedule (F2) and Cancel are offered only for CONFIRMED appointments -->
                <a class="btn btn-sm" href="<%= request.getContextPath() %>/reschedule?appointment_id=<%= Html.esc(apptId) %>">Reschedule</a>
                <form method="post" action="<%= request.getContextPath() %>/cancel" style="display:inline;">
                    <input type="hidden" name="appointment_id" value="<%= Html.esc(apptId) %>">
                    <button type="submit" class="btn-sm btn-danger">Cancel</button>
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
