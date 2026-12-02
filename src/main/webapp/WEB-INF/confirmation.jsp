<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<!DOCTYPE html>
<html>
<head>
  <meta charset="UTF-8">
  <title>MediBook - Booking Confirmation</title>
</head>
<body>
<!-- Top navigation bar -->
<div>
  <span>Welcome, <strong>${not empty sessionScope.patient_name ? sessionScope.patient_name : "Patient"}</strong></span> |
  <a href="${pageContext.request.contextPath}/book">Book Another</a> |
  <a href="${pageContext.request.contextPath}/my-appointments">My Appointments</a> |
  <a href="${pageContext.request.contextPath}/logout">Logout</a>
</div>
<hr/>

<h2>Appointment Confirmed</h2>

<!-- Booking and invoice summary fields passed from BookServlet -->
<div>
  <p><strong>Appointment ID:</strong> ${appointmentId}</p>
  <p><strong>Status:</strong> ${status}</p>
  <p><strong>Doctor:</strong> ${doctorName}</p>
  <p><strong>Room:</strong> ${room}</p>
  <p><strong>Date:</strong> ${slotDate}</p>
  <p><strong>Time:</strong> ${startTime}</p>
  <p><strong>Total to Pay:</strong> ${totalFormatted}</p>
  <p><strong>Notification Status:</strong> ${notification}</p>
</div>
</body>
</html>