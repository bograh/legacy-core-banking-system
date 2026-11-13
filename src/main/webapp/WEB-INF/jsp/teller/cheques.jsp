<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Cheques</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="content">
    <h2>Cheque deposits</h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="box">
        <h3>Pay in a cheque</h3>
        <form method="post" action="${ctx}/teller/cheques">
            Account <input name="accountNumber" size="12" required/>
            Amount <input name="amount" size="10" required/>
            Drawn on (routing no.) <input name="drawerBankCode" size="10" required/>
            Drawer account <input name="drawerAccount" size="14" required/>
            Cheque no. <input name="chequeNumber" size="8"/>
            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
            <input type="submit" value="Pay in"/>
        </form>
        <p class="hint">The account is credited now and the amount is held until the cheque clears. Tell the customer the date funds are available.</p>
    </div>
    <div class="box">
        <h3>Recent cheques</h3>
        <c:if test="${admin}">
            <form method="post" action="${ctx}/teller/cheques/clearing" style="margin-bottom:8px">
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                <input type="submit" value="Run clearing now"/> <span class="hint">normally 07:00 every day</span>
            </form>
        </c:if>
        <table class="grid">
            <tr><th>Ref</th><th>Paid in</th><th>Account</th><th class="amount">Amount</th><th>Drawn on</th><th>Cheque</th>
                <th>Funds available</th><th>Status</th><th></th></tr>
            <c:forEach items="${cheques}" var="q">
                <tr><td>${q.chequeRef}</td><td><fmt:formatDate value="${q.depositedAt}" pattern="dd/MM/yyyy HH:mm"/> ${q.depositedBy}</td>
                    <td><a href="${ctx}/teller/accounts/${q.account.accountNumber}">${q.account.accountNumber}</a></td>
                    <td class="amount">${q.amount}</td><td>${q.drawerBankCode} / <c:out value="${q.drawerAccount}"/></td>
                    <td><c:out value="${q.chequeNumber}"/></td><td>${q.clearDate}</td>
                    <td>${q.status}<c:if test="${not empty q.returnReason}"><br/><span class="hint"><c:out value="${q.returnReason}"/></span></c:if></td>
                    <td><c:if test="${q.status ne 'RETURNED'}">
                        <form method="post" action="${ctx}/teller/cheques/${q.chequeRef}/return" style="display:inline">
                            <input name="reason" size="14" placeholder="return reason" required/>
                            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                            <input type="submit" value="Return"/>
                        </form></c:if></td></tr>
            </c:forEach>
            <c:if test="${empty cheques}"><tr><td colspan="9">No cheques.</td></tr></c:if>
        </table>
    </div>
</div>
</body>
</html>
