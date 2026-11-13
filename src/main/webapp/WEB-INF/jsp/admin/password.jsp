<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Change password</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<div class="content">
    <h2>Change your password</h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="box" style="max-width:460px">
        <c:if test="${forced}"><p>You are using a temporary password. Choose your own before you continue.</p></c:if>
        <form method="post" action="${pageContext.request.contextPath}/staff/password">
            <table>
                <tr><td>Current password</td><td><input type="password" name="current" autocomplete="current-password"/></td></tr>
                <tr><td>New password</td><td><input type="password" name="replacement" autocomplete="new-password"/></td></tr>
                <tr><td>Again</td><td><input type="password" name="confirm" autocomplete="new-password"/></td></tr>
            </table>
            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
            <input type="submit" value="Change password"/>
        </form>
        <p class="hint">At least 10 characters, with letters and digits.</p>
    </div>
</div>
</body>
</html>
