<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <title>MediBook - Book Appointment</title>
</head>
<body>
<!-- Navigation bar -->
<div>
    <span>Welcome, <strong>${not empty sessionScope.patient_name ? sessionScope.patient_name : "Patient"}</strong></span> |
    <a href="${pageContext.request.contextPath}/my-appointments">My Appointments</a> |
    <a href="${pageContext.request.contextPath}/logout">Logout</a>
</div>
<hr/>

<h2>Book an Appointment</h2>

<!-- Price breakdown section if quote data is provided -->
<% if (request.getAttribute("quoteTotal") != null) { %>
<div>
    <h3>Price Breakdown</h3>
    <p>Consultation Fee: <strong>${consultationFee}</strong></p>
    <p>Loyalty Discount: <strong>${loyaltyDiscount}</strong></p>
    <p>Insurance Covered: <strong>${insuranceCovered}</strong></p>
    <p>Booking Fee: <strong>${bookingFee}</strong></p>
    <p>Total to Pay: <strong>${quoteTotal}</strong></p>
</div>
<hr/>
<% } %>

<!-- Booking form submitting to BookServlet (/book) -->
<form method="post" action="${pageContext.request.contextPath}/book">
    <div>
        <label for="doctor_id">Doctor ID:</label><br/>
        <input type="number" id="doctor_id" name="doctor_id" value="${doctorId}" required />
    </div>
    <br/>

    <div>
        <label for="slot_id">Slot ID:</label><br/>
        <input type="number" id="slot_id" name="slot_id" value="${slotId}" required />
    </div>
    <br/>

    <div>
        <label for="reason">Reason for Visit:</label><br/>
        <input type="text" id="reason" name="reason" value="${reason}" required />
    </div>
    <br/>

    <button type="submit">Confirm Booking</button>
</form>
</body>
</html>