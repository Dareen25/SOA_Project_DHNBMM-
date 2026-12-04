<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List, java.util.Map" %>
<%
    // Retrieve current doctor filter value and normalize null to empty string
    String doctorId = (String) request.getAttribute("doctorId");
    if (doctorId == null) {
        doctorId = "";
    }

    // Retrieve selected appointment date and normalize null to empty string
    String selectedDate = (String) request.getAttribute("selectedDate");
    if (selectedDate == null) {
        selectedDate = "";
    }

    // Retrieve appointment rows list without nested generics inside JSP scriptlet
    List appointments = (List) request.getAttribute("appointments");
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Doctor Dashboard - MediBook</title>
    <!-- Link shared stylesheet for consistent UI styling -->
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<!-- Main container for doctor schedule and visit completion actions -->
<div class="container">
    <!-- Page heading for doctor daily schedule -->
    <h1>Doctor Dashboard</h1>

    <!-- GET filter form to load appointments for a specific doctor and date -->
    <form method="get" action="<%= request.getContextPath() %>/doctor">
        <!-- Input field for target doctor ID -->
        <label for="doctor_id">Doctor ID</label>
        <input type="text" id="doctor_id" name="doctor_id" value="<%= doctorId %>" placeholder="Enter Doctor ID" required>

        <!-- Date picker for filtering appointments on a specific day -->
        <label for="date">Date</label>
        <input type="date" id="date" name="date" value="<%= selectedDate %>" required>

        <!-- Submit button to fetch matching appointments -->
        <button type="submit">Load Appointments</button>
    </form>

    <hr style="margin: 24px 0; border: none; border-top: 1px solid #e9ecef;">

    <%
        // Prompt user to select a doctor ID when initial page opens without a doctor filter
        if (doctorId.isEmpty()) {
    %>
    <p style="text-align: center;">Enter a Doctor ID and date above to view daily appointments.</p>
    <%
        // Display empty state when a doctor ID was queried but no appointments exist
    } else if (appointments == null || appointments.isEmpty()) {
    %>
    <p style="text-align: center;">No appointments found for this doctor on the selected date.</p>
    <%
        // Render table of appointments for the chosen doctor and date
    } else {
    %>
    <!-- Table displaying daily appointments and completion action -->
    <table>
        <thead>
        <tr>
            <th>Appointment ID</th>
            <th>Patient Name</th>
            <th>Date</th>
            <th>Time</th>
            <th>Reason</th>
            <th>Status</th>
            <th>Action</th>
        </tr>
        </thead>
        <tbody>
        <%
            // Loop through each appointment map and safely read string fields
            for (Object obj : appointments) {
                Map appt = (Map) obj;
                String apptId = appt.get("appointment_id") != null ? appt.get("appointment_id").toString() : "";
                String patientName = appt.get("patient_name") != null ? appt.get("patient_name").toString() : "";
                String slotDate = appt.get("slot_date") != null ? appt.get("slot_date").toString() : "";
                String startTime = appt.get("start_time") != null ? appt.get("start_time").toString() : "";
                String reason = appt.get("reason") != null ? appt.get("reason").toString() : "";
                String status = appt.get("status") != null ? appt.get("status").toString() : "";
        %>
        <tr>
            <!-- Appointment identifier -->
            <td><%= apptId %></td>
            <!-- Patient full name -->
            <td><%= patientName %></td>
            <!-- Scheduled appointment date -->
            <td><%= slotDate %></td>
            <!-- Scheduled start time -->
            <td><%= startTime %></td>
            <!-- Visit reason or notes -->
            <td><%= reason %></td>
            <!-- Current status such as CONFIRMED or COMPLETED -->
            <td><%= status %></td>
            <!-- Action column: show "Mark completed" button only for CONFIRMED visits -->
            <td>
                <%
                    if ("CONFIRMED".equalsIgnoreCase(status)) {
                %>
                <!-- POST form sending appointment ID and current filters to /doctor -->
                <form method="post" action="<%= request.getContextPath() %>/doctor" style="display:inline;">
                    <input type="hidden" name="appointment_id" value="<%= apptId %>">
                    <input type="hidden" name="doctor_id" value="<%= doctorId %>">
                    <input type="hidden" name="date" value="<%= selectedDate %>">
                    <button type="submit" class="btn-sm">Mark completed</button>
                </form>
                <%
                } else {
                %>
                <!-- Placeholder when appointment is already completed or cancelled -->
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