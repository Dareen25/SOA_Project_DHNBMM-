<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.example.medibook.Html, com.example.medibook.ApiClient" %>
<%
    // The message always comes from the failing service (error.message) or a servlet.
    String errorMessage = (String) request.getAttribute("errorMessage");
    if (errorMessage == null || errorMessage.isBlank()) {
        errorMessage = ApiClient.UNAVAILABLE_MESSAGE;
    }
    boolean loggedIn = session.getAttribute("patient_id") != null;
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Error | <%= Html.esc(Html.clinicName()) %></title>
    <link rel="stylesheet" href="<%= request.getContextPath() %>/css/style.css">
</head>
<body>
<!-- Centered card container for displaying standardized error messages -->
<div class="card">
    <h2>Something went wrong</h2>

    <!-- Friendly message built from the service's error.message (never a stack trace) -->
    <div class="error-msg"><%= Html.esc(errorMessage) %></div>

    <% if (loggedIn) { %>
    <a href="<%= request.getContextPath() %>/doctors" class="btn">Back to doctors</a>
    <% } else { %>
    <a href="<%= request.getContextPath() %>/login" class="btn">Back to login</a>
    <% } %>
</div>
</body>
</html>
