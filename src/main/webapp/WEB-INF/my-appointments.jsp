<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List" %>
<%@ page import="java.util.Map" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>MediBook - My Appointments</title>
    <!-- Link shared stylesheet for consistent UI styling -->
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<!-- Main container for navigation, patient summary, and appointments list -->
<div class="container">
    <!-- Top navigation bar -->
    <div style="display:flex; flex-wrap:wrap; justify-content:space-between; align-items:center; gap:12px; margin-bottom:16px;">
        <span>Welcome, <strong>${not empty sessionScope.patient_name ? sessionScope.patient_name : "Patient"}</strong></span>
        <div style="display:flex; gap:14px; flex-wrap:wrap;">
            <a href="${pageContext.request.contextPath}/book">Book Appointment</a>
            <a href="${pageContext.request.contextPath}/my-appointments">My Appointments</a>
            <a href="${pageContext.request.contextPath}/logout">Logout</a>
        </div>
    </div>
    <hr style="margin: 16px 0 24px 0; border: none; border-top: 1px solid #e9ecef;">

    <h2>My Appointments</h2>

    <%
        // Optional patient summary info such as insurance plan and completed visits count
        if (request.getAttribute("insurancePlanCode") != null || request.getAttribute("completedVisits") != null) {
    %>
    <div style="background-color:#f8f9fa; padding:12px 16px; border-radius:6px; margin-bottom:20px; font-size:14px;">
        <%
            if (request.getAttribute("insurancePlanCode") != null) {
        %>
        <span><strong>Insurance Plan:</strong> <%= request.getAttribute("insurancePlanCode") %></span>
        <%
            }
            if (request.getAttribute("completedVisits") != null) {
                if (request.getAttribute("insurancePlanCode") != null) {
        %>
        <span>&nbsp;|&nbsp;</span>
        <%
            }
        %>
        <span><strong>Completed Visits:</strong> <%= request.getAttribute("completedVisits") %></span>
        <%
            }
        %>
    </div>
    <%
        }

        List appointments = (List) request.getAttribute("appointments");
        if (appointments == null || appointments.isEmpty()) {
    %>
    <!-- Empty state message when the patient has no appointments -->
    <p style="text-align:center;">You have no appointments yet.</p>
    <%
    } else {
    %>
    <!-- Appointments table -->
    <table>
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
            // Render each appointment row and show Cancel button only for CONFIRMED status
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
                <%
                    if ("CONFIRMED".equalsIgnoreCase(String.valueOf(appt.get("status")))) {
                %>
                <!-- Cancel form for confirmed appointments -->
                <form method="post" action="${pageContext.request.contextPath}/cancel" style="display:inline;">
                    <input type="hidden" name="appointment_id" value="<%= appt.get("appointment_id") %>">
                    <button type="submit" class="btn-sm btn-danger">Cancel</button>
                </form>
                <%
                } else {
                %>
                <span>-</span>
                <%
                    }
                %>
            </td>
        </tr>
        <%
            }
        %>
        </tbody>
    </table>
    <%
        }
    %>
</div>
</body>
</html>