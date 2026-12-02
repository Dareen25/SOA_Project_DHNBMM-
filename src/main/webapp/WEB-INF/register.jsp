<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <title>MediBook - Patient Register</title>
</head>
<body>
<h2>Patient Registration</h2>

<form method="post" action="${pageContext.request.contextPath}/register">
    <div>
        <label for="name">Full Name:</label><br/>
        <input type="text" id="name" name="name" required />
    </div>
    <br/>
    <div>
        <label for="email">Email:</label><br/>
        <input type="email" id="email" name="email" required />
    </div>
    <br/>
    <div>
        <label for="phone">Phone (optional):</label><br/>
        <input type="text" id="phone" name="phone" />
    </div>
    <br/>
    <div>
        <label for="password">Password:</label><br/>
        <input type="password" id="password" name="password" required />
    </div>
    <br/>
    <button type="submit">Register</button>
</form>

<p>Already have an account? <a href="${pageContext.request.contextPath}/login">Login here</a></p>
</body>
</html>