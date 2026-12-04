<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>MediBook - Booking Confirmation</title>
  <!-- Link shared stylesheet for consistent UI styling -->
  <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<!-- Centered card container for appointment confirmation details -->
<div class="card">
  <!-- Top navigation bar for patient session -->
  <div style="display:flex; flex-wrap:wrap; justify-content:space-between; align-items:center; gap:8px; margin-bottom:14px; font-size:13px;">
    <span>Welcome, <strong>${not empty sessionScope.patient_name ? sessionScope.patient_name : "Patient"}</strong></span>
    <div style="display:flex; gap:10px; flex-wrap:wrap;">
      <a href="${pageContext.request.contextPath}/book">Book Another</a>
      <a href="${pageContext.request.contextPath}/my-appointments">My Appointments</a>
      <a href="${pageContext.request.contextPath}/logout">Logout</a>
    </div>
  </div>
  <hr style="margin: 12px 0 20px 0; border: none; border-top: 1px solid #e9ecef;">

  <h2>Appointment Confirmed</h2>

  <!-- Booking, schedule, invoice, and notification summary passed from BookServlet -->
  <div style="background-color:#f8f9fa; padding:16px; border-radius:8px; border:1px solid #e9ecef; font-size:14px;">
    <p style="margin-bottom:8px;"><strong>Appointment ID:</strong> ${appointmentId}</p>
    <p style="margin-bottom:8px;"><strong>Status:</strong> ${status}</p>
    <p style="margin-bottom:8px;"><strong>Doctor:</strong> ${doctorName}</p>
    <p style="margin-bottom:8px;"><strong>Room:</strong> ${room}</p>
    <p style="margin-bottom:8px;"><strong>Date:</strong> ${slotDate}</p>
    <p style="margin-bottom:8px;"><strong>Time:</strong> ${startTime}</p>
    <p style="margin-bottom:8px; color:#0d6efd;"><strong>Total to Pay:</strong> ${totalFormatted}</p>
    <p style="margin-bottom:0;"><strong>Notification Status:</strong> ${notification}</p>
  </div>
</div>
</body>
</html>