<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <title>MediBook - Login</title>
</head>
<body>
<h2>Patient Login</h2>

<form method="post" action="${pageContext.request.contextPath}/login">
    <div>
        <label for="email">Email:</label><br/>
        <input type="email" id="email" name="email" required />
    </div>
    <br/>
    <div>
        <label for="password">Password:</label><br/>
        <input type="password" id="password" name="password" required />
    </div>
    <br/>
    <button type="submit">Login</button>
</form>

<p>Don't have an account? <a href="${pageContext.request.contextPath}/register">Register here</a></p>
</body>
</html>