<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.example.medibook.Html" %>
<%
    String pageTitle = "Booking confirmation";
    // "SENT" or "FAILED": a failed notification does not cancel the booking
    String notification = String.valueOf(request.getAttribute("notification"));
%>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<!-- Booking, schedule, invoice and notification summary passed from BookServlet -->
<div class="card">
    <h2>Appointment confirmed</h2>

    <div style="background-color:#f2f6f7; padding:16px; border-radius:8px; border:1px solid #d7e1e4; font-size:14px;">
        <p style="margin-bottom:8px;"><strong>Appointment number:</strong> <%= Html.esc(request.getAttribute("appointmentId")) %></p>
        <p style="margin-bottom:8px;"><strong>Status:</strong> <%= Html.esc(request.getAttribute("status")) %></p>
        <p style="margin-bottom:8px;"><strong>Doctor:</strong> <%= Html.esc(request.getAttribute("doctorName")) %></p>
        <p style="margin-bottom:8px;"><strong>Room:</strong> <%= Html.esc(request.getAttribute("room")) %></p>
        <p style="margin-bottom:8px;"><strong>Date:</strong> <%= Html.esc(request.getAttribute("slotDate")) %></p>
        <p style="margin-bottom:8px;"><strong>Time:</strong> <%= Html.esc(request.getAttribute("startTime")) %></p>
        <p style="margin-bottom:8px;"><strong>Total to pay:</strong> <%= Html.esc(request.getAttribute("totalFormatted")) %></p>
        <p style="margin-bottom:0;"><strong>Notification:</strong> <%= Html.esc(notification) %>
            <% if ("FAILED".equals(notification)) { %>(your appointment is still booked)<% } %></p>
    </div>

    <p style="margin-top: 16px; text-align: center;">
        <a href="<%= request.getContextPath() %>/my-appointments">My appointments</a>
        &nbsp;|&nbsp;
        <a href="<%= request.getContextPath() %>/doctors">Book another</a>
    </p>
</div>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
