<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List" %>
<%@ page import="java.util.Map" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <title>MediBook - My Appointments</title>
</head>
<body>
<!-- Top navigation bar -->
<div>
    <span>Welcome, <strong>${not empty sessionScope.patient_name ? sessionScope.patient_name : "Patient"}</strong></span> |
    <a href="${pageContext.request.contextPath}/book">Book Appointment</a> |
    <a href="${pageContext.request.contextPath}/my-appointments">My Appointments</a> |
    <a href="${pageContext.request.contextPath}/logout">Logout</a>
</div>
<hr/>

<h2>My Appointments</h2>

<!-- Optional patient summary info -->
<% if (request.getAttribute("insurancePlanCode") != null || request.getAttribute("completedVisits") != null) { %>
<div>
    <% if (request.getAttribute("insurancePlanCode") != null) { %>
    <span><strong>Insurance Plan:</strong> <%= request.getAttribute("insurancePlanCode") %></span>
    <% } %>
    <% if (request.getAttribute("completedVisits") != null) { %>
    &nbsp;|&nbsp;
    <span><strong>Completed Visits:</strong> <%= request.getAttribute("completedVisits") %></span>
    <% } %>
</div>
<br/>
<% } %>

<%
    List appointments = (List) request.getAttribute("appointments");
    if (appointments == null || appointments.isEmpty()) {
%>
<p>You have no appointments yet.</p>
<%
} else {
%>
<!-- Appointments table -->
<table border="1" cellpadding="8" cellspacing="0">
    <thead>
    <tr>
        <th>ID</th>
        <th>Doctor</th>
        <th>Date</th>
        <th>Time</th>
        <th>Reason</th>
        <th>Status</th>
        <th>Action</th>
    </tr>
    </thead>
    <tbody>
    <%
        for (Object obj : appointments) {
            Map appt = (Map) obj;
    %>
    <tr>
        <td><%= appt.get("appointment_id") %></td>
        <td><%= appt.get("doctor_name") %></td>
        <td><%= appt.get("slot_date") %></td>
        <td><%= appt.get("start_time") %></td>
        <td><%= appt.get("reason") %></td>
        <td><%= appt.get("status") %></td>
        <td>
            <% if ("CONFIRMED".equalsIgnoreCase(String.valueOf(appt.get("status")))) { %>
            <!-- Cancel form for confirmed appointments -->
            <form method="post" action="${pageContext.request.contextPath}/cancel" style="display:inline;">
                <input type="hidden" name="appointment_id" value="<%= appt.get("appointment_id") %>" />
                <button type="submit">Cancel</button>
            </form>
            <% } else { %>
            -
            <% } %>
        </td>
    </tr>
    <% } %>
    </tbody>
</table>
<%
    }
%>
</body>
</html>