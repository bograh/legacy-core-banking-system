<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - New customer</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<div class="content">
    <h2>Onboard new customer</h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="box">
        <form method="post" action="${pageContext.request.contextPath}/teller/customers">
            <table>
                <tr><td>First name / company *</td><td><input name="firstName" size="30" required/></td></tr>
                <tr><td>Last name</td><td><input name="lastName" size="30"/></td></tr>
                <tr><td>Email</td><td><input name="email" size="30"/></td></tr>
                <tr><td>Phone</td><td><input name="phone" size="20"/></td></tr>
                <tr><td>Online banking login</td><td><input name="username" size="20"/></td></tr>
                <tr><td colspan="2"><hr/>Account to open once KYC is verified (optional)</td></tr>
                <tr><td>Account type</td><td>
                    <select name="accountType">
                        <option value="">-- none --</option>
                        <option value="SAVINGS">Savings</option>
                        <option value="CURRENT">Current</option>
                    </select></td></tr>
                <tr><td>Initial deposit</td><td><input name="initialDeposit" size="10"/></td></tr>
            </table>
            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
            <input type="submit" value="Create customer"/>
        </form>
        <p class="hint">The customer is created as KYC PENDING. A second officer checks the ID and address documents
            and approves the KYC verification in the approval queue; any account requested here is opened then.</p>
    </div>
</div>
</body>
</html>
