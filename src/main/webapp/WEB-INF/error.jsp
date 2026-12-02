<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <title>MediBook - Error</title>
</head>
<body>
<h2>Error</h2>
<p>${not empty errorMessage ? errorMessage : "This service is temporarily unavailable, please try again"}</p>
<a href="${pageContext.request.contextPath}/login">Back to Login</a>
</body>
</html>