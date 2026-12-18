<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.example.medibook.Html" %>
<%
    // Message forwarded by LoginServlet, and the notice shown after a successful registration
    String errorMessage = (String) request.getAttribute("errorMessage");
    boolean justRegistered = "1".equals(request.getParameter("registered"));
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Login | <%= Html.esc(Html.clinicName()) %></title>
    <link rel="stylesheet" href="<%= request.getContextPath() %>/css/style.css">
</head>
<body>
<!-- Centered card container for patient login form -->
<div class="card">
    <h2><%= Html.esc(Html.clinicName()) %> - Patient Login</h2>

    <% if (justRegistered) { %>
    <p style="margin-bottom: 14px; color: #0a4f55;">Registration complete. Please log in.</p>
    <% } %>

    <% if (errorMessage != null && !errorMessage.isBlank()) { %>
    <div class="error-msg"><%= Html.esc(errorMessage) %></div>
    <% } %>

    <!-- Submit credentials via POST to LoginServlet -->
    <form method="post" action="<%= request.getContextPath() %>/login">
        <label for="email">Email</label>
        <input type="email" id="email" name="email" placeholder="name@example.com" required>

        <label for="password">Password</label>
        <input type="password" id="password" name="password" placeholder="Enter your password" required>

        <button type="submit">Login</button>
    </form>

    <p style="margin-top: 16px; text-align: center; font-size: 14px;">
        Don't have an account?
        <a href="<%= request.getContextPath() %>/register">Register here</a>
    </p>
</div>
</body>
</html>
