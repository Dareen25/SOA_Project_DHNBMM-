<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>MediBook - Book Appointment</title>
    <!-- Link shared stylesheet for consistent UI styling -->
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<!-- Centered card container for appointment booking and optional price quote -->
<div class="card">
    <!-- Top navigation links for patient session -->
    <div style="display:flex; flex-wrap:wrap; justify-content:space-between; align-items:center; gap:8px; margin-bottom:14px; font-size:13px;">
        <span>Welcome, <strong>${not empty sessionScope.patient_name ? sessionScope.patient_name : "Patient"}</strong></span>
        <div style="display:flex; gap:10px;">
            <a href="${pageContext.request.contextPath}/my-appointments">My Appointments</a>
            <a href="${pageContext.request.contextPath}/logout">Logout</a>
        </div>
    </div>
    <hr style="margin: 12px 0 20px 0; border: none; border-top: 1px solid #e9ecef;">

    <h2>Book an Appointment</h2>

    <%
        // Display price breakdown box when quote data is provided in the request
        if (request.getAttribute("quoteTotal") != null) {
    %>
    <!-- Price breakdown summary before confirming the booking -->
    <div style="background-color:#f8f9fa; padding:14px 16px; border-radius:8px; border:1px solid #e9ecef; margin-bottom:20px; font-size:14px;">
        <h3 style="margin-bottom:10px; color:#2c3e50;">Price Breakdown</h3>
        <p style="margin-bottom:6px;">Consultation Fee: <strong>${consultationFee}</strong></p>
        <p style="margin-bottom:6px;">Loyalty Discount: <strong>${loyaltyDiscount}</strong></p>
        <p style="margin-bottom:6px;">Insurance Covered: <strong>${insuranceCovered}</strong></p>
        <p style="margin-bottom:6px;">Booking Fee: <strong>${bookingFee}</strong></p>
        <hr style="margin:10px 0; border:none; border-top:1px solid #dee2e6;">
        <p style="margin-bottom:0; color:#0d6efd;">Total to Pay: <strong>${quoteTotal}</strong></p>
    </div>
    <%
        }
    %>

    <!-- Booking form submitting to BookServlet (/book) -->
    <form method="post" action="${pageContext.request.contextPath}/book">
        <!-- Target doctor ID -->
        <label for="doctor_id">Doctor ID</label>
        <input type="number" id="doctor_id" name="doctor_id" value="${doctorId}" placeholder="Enter Doctor ID" required>

        <!-- Target available slot ID -->
        <label for="slot_id">Slot ID</label>
        <input type="number" id="slot_id" name="slot_id" value="${slotId}" placeholder="Enter Slot ID" required>

        <!-- Reason for scheduling the visit -->
        <label for="reason">Reason for Visit</label>
        <input type="text" id="reason" name="reason" value="${reason}" placeholder="Enter reason for visit" required>

        <!-- Submit button to finalize booking -->
        <button type="submit">Confirm Booking</button>
    </form>
</div>
</body>
</html>