<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Login</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<div class="header"><span class="bank">Harbor Point Bank</span> &nbsp;|&nbsp; Core Banking</div>
<div class="login box">
    <h3>Sign in</h3>
    <c:if test="${param.error != null}"><p class="error">Invalid username or password.</p></c:if>
    <c:if test="${param.logout != null}"><p>You have been signed out.</p></c:if>
    <form method="post" action="${pageContext.request.contextPath}/login">
        <table>
            <tr><td>Username</td><td><input type="text" name="username" autofocus/></td></tr>
            <tr><td>Password</td><td><input type="password" name="password"/></td></tr>
        </table>
        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
        <p><input type="submit" value="Login"/></p>
    </form>
    <!-- dev users: see README -->
</div>
</body>
</html>
