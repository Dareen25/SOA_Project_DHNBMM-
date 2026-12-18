<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.example.medibook.Html" %>
<%
    // Read error message passed by RegisterServlet when registration fails
    String errorMessage = (String) request.getAttribute("errorMessage");
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Register | <%= Html.esc(Html.clinicName()) %></title>
    <!-- Link shared stylesheet for consistent UI styling -->
    <link rel="stylesheet" href="<%= request.getContextPath() %>/css/style.css">
</head>
<body>
<!-- Centered card container for patient registration form -->
<div class="card">
    <h2><%= Html.esc(Html.clinicName()) %> - Register</h2>

    <%
        // Display alert box when registration fails with an error message
        if (errorMessage != null && !errorMessage.isBlank()) {
    %>
    <div class="error-msg"><%= Html.esc(errorMessage) %></div>
    <%
        }
    %>

    <!-- Submit registration data via POST to RegisterServlet -->
    <form method="post" action="<%= request.getContextPath() %>/register">
        <!-- Patient full name -->
        <label for="full_name">Full Name</label>
        <input type="text" id="full_name" name="full_name"
               value="<%= Html.esc(request.getParameter("full_name")) %>" placeholder="Enter full name" required>

        <!-- Patient email address -->
        <label for="email">Email</label>
        <input type="email" id="email" name="email"
               value="<%= Html.esc(request.getParameter("email")) %>" placeholder="name@example.com" required>

        <!-- Patient phone number -->
        <label for="phone">Phone</label>
        <input type="text" id="phone" name="phone"
               value="<%= Html.esc(request.getParameter("phone")) %>" placeholder="Enter phone number" required>

        <!-- Account password -->
        <label for="password">Password</label>
        <input type="password" id="password" name="password"
               placeholder="Create a password" required>

        <!-- Allowed insurance plan options -->
        <label for="insurance_plan_code">Insurance Plan</label>
        <select id="insurance_plan_code" name="insurance_plan_code">
            <option value="none" ${param.insurance_plan_code == 'none' || empty param.insurance_plan_code ? 'selected' : ''}>none</option>
            <option value="BASIC" ${param.insurance_plan_code == 'BASIC' ? 'selected' : ''}>BASIC</option>
            <option value="GOLD" ${param.insurance_plan_code == 'GOLD' ? 'selected' : ''}>GOLD</option>
            <option value="STAFF" ${param.insurance_plan_code == 'STAFF' ? 'selected' : ''}>STAFF</option>
        </select>

        <!-- Submit registration form -->
        <button type="submit">Register</button>
    </form>

    <!-- Link back to login page -->
    <p style="margin-top: 16px; text-align: center; font-size: 14px;">
        Already have an account?
        <a href="<%= request.getContextPath() %>/login">Login here</a>
    </p>
</div>
</body>
</html>