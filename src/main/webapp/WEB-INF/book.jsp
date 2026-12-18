<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.example.medibook.Html" %>
<%
    // Everything below is prepared by QuoteServlet (doctor, slot and the Billing quote)
    String doctorId = String.valueOf(request.getAttribute("doctorId"));
    String slotId = String.valueOf(request.getAttribute("slotId"));
    String pageTitle = "Book an appointment";
%>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<!-- Booking summary, price breakdown, and the form that confirms the booking -->
<div class="card">
    <h2>Book an appointment</h2>

    <!-- Booking summary -->
    <p style="margin-bottom: 6px;"><strong>Doctor:</strong> <%= Html.esc(request.getAttribute("doctorName")) %>
        (<%= Html.esc(request.getAttribute("doctorSpecialty")) %>)</p>
    <p style="margin-bottom: 6px;"><strong>Room:</strong> <%= Html.esc(request.getAttribute("doctorRoom")) %></p>
    <p style="margin-bottom: 6px;"><strong>Date:</strong> <%= Html.esc(Html.friendlyDate(String.valueOf(request.getAttribute("slotDate")))) %></p>
    <p style="margin-bottom: 16px;"><strong>Time:</strong> <%= Html.esc(request.getAttribute("startTime")) %></p>

    <!-- Price breakdown (Billing quote) shown BEFORE the patient confirms -->
    <div style="background-color:#f2f6f7; padding:14px 16px; border-radius:8px; border:1px solid #d7e1e4; margin-bottom:20px; font-size:14px;">
        <h3 style="margin-bottom:10px;">Price breakdown</h3>
        <p style="margin-bottom:6px;">Consultation fee: <strong><%= Html.esc(request.getAttribute("consultationFee")) %></strong></p>
        <p style="margin-bottom:6px;">Loyalty discount: <strong>- <%= Html.esc(request.getAttribute("loyaltyDiscount")) %></strong></p>
        <p style="margin-bottom:6px;">Insurance covered (<%= Html.esc(request.getAttribute("insurancePlan")) %>): <strong>- <%= Html.esc(request.getAttribute("insuranceCovered")) %></strong></p>
        <p style="margin-bottom:6px;">Booking fee: <strong><%= Html.esc(request.getAttribute("bookingFee")) %></strong></p>
        <hr style="margin:10px 0; border:none; border-top:1px solid #d7e1e4;">
        <p style="margin-bottom:0;">Total to pay: <strong><%= Html.esc(request.getAttribute("quoteTotal")) %></strong></p>
    </div>

    <!-- Confirm: BookServlet (POST /book) calls the Appointment Service -->
    <form method="post" action="<%= request.getContextPath() %>/book">
        <input type="hidden" name="doctor_id" value="<%= Html.esc(doctorId) %>">
        <input type="hidden" name="slot_id" value="<%= Html.esc(slotId) %>">

        <label for="reason">Reason for visit</label>
        <input type="text" id="reason" name="reason" maxlength="255" placeholder="Enter reason for visit" required>

        <button type="submit">Confirm booking</button>
    </form>
    <p style="margin-top: 14px; text-align: center;">
        <a href="<%= request.getContextPath() %>/slots?doctor_id=<%= Html.esc(doctorId) %>">Choose another time</a>
    </p>
</div>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
