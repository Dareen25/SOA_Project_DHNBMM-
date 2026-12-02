<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <title>MediBook - Patient Registration</title>
</head>
<body>
<h2>Register New Patient</h2>

<%-- Display error message if registration fails --%>
<% if (request.getAttribute("errorMessage") != null) { %>
<p style="color:red;"><%= request.getAttribute("errorMessage") %></p>
<% } %>

<%-- Submit registration form to RegisterServlet --%>
<form method="post" action="${pageContext.request.contextPath}/register">
    <div>
        <label for="full_name">Full Name:</label><br/>
        <input type="text" id="full_name" name="full_name"
               value="${param.full_name}" required />
    </div>
    <br/>

    <div>
        <label for="email">Email:</label><br/>
        <input type="email" id="email" name="email"
               value="${param.email}" required />
    </div>
    <br/>

    <div>
        <label for="phone">Phone:</label><br/>
        <input type="text" id="phone" name="phone"
               value="${param.phone}" required />
    </div>
    <br/>

    <div>
        <label for="password">Password:</label><br/>
        <input type="password" id="password" name="password" required />
    </div>
    <br/>

    <div>
        <label for="insurance_plan_code">Insurance Plan:</label><br/>
        <%-- Insurance plan options allowed by the system --%>
        <select id="insurance_plan_code" name="insurance_plan_code">
            <option value="none" ${param.insurance_plan_code == 'none' || empty param.insurance_plan_code ? 'selected' : ''}>none</option>
            <option value="BASIC" ${param.insurance_plan_code == 'BASIC' ? 'selected' : ''}>BASIC</option>
            <option value="GOLD" ${param.insurance_plan_code == 'GOLD' ? 'selected' : ''}>GOLD</option>
            <option value="STAFF" ${param.insurance_plan_code == 'STAFF' ? 'selected' : ''}>STAFF</option>
        </select>
    </div>
    <br/>

    <button type="submit">Register</button>
</form>

<br/>
<p>Already have an account? <a href="${pageContext.request.contextPath}/login">Login here</a></p>
</body>
</html>