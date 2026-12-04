<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>MediBook - Error</title>
    <!-- Link shared stylesheet for consistent UI styling -->
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<!-- Centered card container for displaying standardized error messages -->
<div class="card">
    <h2>Error</h2>

    <!-- Standardized error alert box with fallback message when errorMessage is empty -->
    <div class="error-msg">
        ${not empty errorMessage ? errorMessage : "This service is temporarily unavailable, please try again"}
    </div>

    <!-- Action button returning the user to the login page -->
    <a href="${pageContext.request.contextPath}/login" class="btn">Back to Login</a>
</div>
</body>
</html>