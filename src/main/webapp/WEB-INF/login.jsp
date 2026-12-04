<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%
    // Retrieve error message if LoginServlet forwarded back with a failure
    String errorMessage = (String) request.getAttribute("errorMessage");
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>MediBook - Login</title>
    <!-- Link shared stylesheet for consistent UI styling -->
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<!-- Centered card container for patient login form -->
<div class="card">
    <h2>Patient Login</h2>

    <%
        // Display alert box when an error message is present in the request
        if (errorMessage != null && !errorMessage.isBlank()) {
    %>
    <div class="error-msg"><%= errorMessage %></div>
    <%
        }
    %>

    <!-- Submit credentials via POST to LoginServlet -->
    <form method="post" action="${pageContext.request.contextPath}/login">
        <!-- Email input field -->
        <label for="email">Email</label>
        <input type="email" id="email" name="email" placeholder="name@example.com" required>

        <!-- Password input field -->
        <label for="password">Password</label>
        <input type="password" id="password" name="password" placeholder="Enter your password" required>

        <!-- Submit button -->
        <button type="submit">Login</button>
    </form>

    <!-- Link to registration page for new patients -->
    <p style="margin-top: 16px; text-align: center; font-size: 14px;">
        Don't have an account?
        <a href="${pageContext.request.contextPath}/register">Register here</a>
    </p>
</div>
</body>
</html>