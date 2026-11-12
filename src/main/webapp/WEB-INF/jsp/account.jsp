<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Account ${account.accountNumber}</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="common/header.jspf" %>
<div class="content">
    <%@ include file="common/messages.jspf" %>
    <div class="box">
        <h3>Account ${account.accountNumber}</h3>
        <table>
            <tr><td>Holder:</td><td><c:out value="${account.ownerName}"/> (${account.customerNumber})</td></tr>
            <tr><td>Type:</td><td>${account.accountType}</td></tr>
            <tr><td>Status:</td><td>${account.status}</td></tr>
            <tr><td>Balance:</td><td><b>${account.formattedBalance}</b> ${account.currency}</td></tr>
            <c:if test="${account.heldAmount gt 0}">
                <tr><td>On hold:</td><td class="negative">${account.heldAmount}</td></tr>
                <tr><td>Available:</td><td>${account.availableBalance}</td></tr>
            </c:if>
            <c:if test="${account.accountType == 'CURRENT'}">
                <tr><td>Overdraft limit:</td><td>${account.overdraftLimit}</td></tr>
            </c:if>
            <c:if test="${account.accountType == 'SAVINGS'}">
                <tr><td>Interest rate:</td><td><fmt:formatNumber value="${account.interestRate}" type="percent" minFractionDigits="2"/> p.a.</td></tr>
            </c:if>
        </table>
    </div>

    <div class="box">
        <h3>Statement</h3>
        <form method="get" action="${pageContext.request.contextPath}/accounts/${account.accountNumber}/statement">
            From <input type="date" name="from"/> To <input type="date" name="to"/>
            <input type="submit" value="View statement"/>
        </form>
        <form method="get" action="${pageContext.request.contextPath}/accounts/${account.accountNumber}/statement/download" style="margin-top:8px">
            Download from <input type="date" name="from" required/> to <input type="date" name="to" required/>
            <button type="submit" name="format" value="csv">CSV</button>
            <button type="submit" name="format" value="print">Printable (PDF)</button>
            <span class="hint">&nbsp;whole days, bank time (New York); up to a year</span>
        </form>
    </div>

    <div class="box">
        <h3>Recent transactions</h3>
        <table class="grid">
            <tr><th>Date</th><th>Reference</th><th>Type</th><th>Description</th><th class="amount">Amount</th><th class="amount">Balance</th></tr>
            <c:forEach items="${transactions}" var="t">
                <tr>
                    <td><fmt:formatDate value="${t.date}" pattern="dd/MM/yyyy HH:mm"/></td>
                    <td>${t.reference}</td>
                    <td>${t.type}</td>
                    <td><c:out value="${t.description}"/></td>
                    <td class="amount">${t.amount}</td>
                    <td class="amount">${t.balanceAfter}</td>
                </tr>
            </c:forEach>
        </table>
    </div>
</div>
</body>
</html>
