<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Online Banking - Payments</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="content">
    <h2>Payments</h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="box">
        <h3>Pay someone</h3>
        <c:choose>
            <c:when test="${empty payees}"><p>You have no payees. <a href="${ctx}/payees">Add a payee</a> first.</p></c:when>
            <c:otherwise>
                <form method="post" action="${ctx}/payments">
                    <table>
                        <tr><td>From</td><td><select name="fromAccount">
                            <c:forEach items="${accounts}" var="a">
                                <option value="${a.accountNumber}">${a.accountNumber} ${a.accountType} (${a.balance})</option>
                            </c:forEach>
                        </select></td></tr>
                        <tr><td>To</td><td><select name="beneficiaryId">
                            <c:forEach items="${payees}" var="p">
                                <option value="${p.id}" ${p.id == selectedPayee ? 'selected' : ''}><c:out value="${p.accountName}"/> (${p.bankCode}/<c:out value="${p.accountNumber}"/>)</option>
                            </c:forEach>
                        </select></td></tr>
                        <tr><td>Amount</td><td><input name="amount" size="10"/></td></tr>
                        <tr><td>Reference</td><td><input name="reference" size="30" maxlength="140"/></td></tr>
                    </table>
                    <input type="hidden" name="requestId" value="${requestId}"/>
                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                    <input type="submit" value="Send payment"/>
                </form>
                <p class="hint">Fee 1.50 per payment. Payments of 5,000.00 or more are checked by the bank before they are sent.
                    Payments after 15:30 (New York) or on a non-banking day are sent the next banking day.</p>
            </c:otherwise>
        </c:choose>
    </div>
    <div class="box">
        <h3>Your payments</h3>
        <table class="grid">
            <tr><th>Reference</th><th>Created</th><th>From</th><th>To</th><th class="amount">Amount</th><th>Value date</th><th>Status</th></tr>
            <c:forEach items="${payments}" var="p">
                <tr><td>${p.paymentRef}</td><td><fmt:formatDate value="${p.createdAt}" pattern="dd/MM/yyyy HH:mm"/></td><td>${p.fromAccount.accountNumber}</td>
                    <td><c:out value="${p.beneficiaryName}"/> ${p.bankCode}/<c:out value="${p.beneficiaryAccount}"/></td>
                    <td class="amount">${p.amount}</td><td>${p.valueDate}</td>
                    <td>${p.status}<c:if test="${not empty p.returnReason}"><br/><span class="hint"><c:out value="${p.returnReason}"/></span></c:if></td></tr>
            </c:forEach>
            <c:if test="${empty payments}"><tr><td colspan="7">No payments.</td></tr></c:if>
        </table>
    </div>
</div>
</body>
</html>
