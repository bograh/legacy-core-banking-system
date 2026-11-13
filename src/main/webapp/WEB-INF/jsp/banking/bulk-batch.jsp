<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB - Bulk file ${batch.batchRef}</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="content">
    <h2>Bulk file ${batch.batchRef} <span class="hint"><c:out value="${batch.fileName}"/></span></h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="box">
        <p>From ${batch.account.accountNumber} &middot; ${batch.lineCount} payments &middot; total <b>${batch.totalAmount}</b>
            &middot; uploaded <fmt:formatDate value="${batch.createdAt}" pattern="dd/MM/yyyy HH:mm"/> by ${batch.createdBy}
            &middot; status <b>${batch.status}</b></p>
        <c:if test="${not empty batch.error}"><p class="negative"><c:out value="${batch.error}"/></p></c:if>
        <c:if test="${batch.status eq 'FAILED'}">
            <form method="post" action="${ctx}/bulk-payments/${batch.batchRef}/retry">
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                <input type="submit" value="Retry"/> <span class="hint">once the problem is fixed, e.g. the account has been funded</span>
            </form>
        </c:if>
        <c:if test="${batch.status eq 'PENDING_APPROVAL'}"><p class="hint">Waiting for the bank to approve the file.</p></c:if>
    </div>
    <div class="box">
        <table class="grid">
            <tr><th>#</th><th>Routing</th><th>Account</th><th>Name</th><th class="amount">Amount</th><th>Reference</th><th>Status</th><th>Payment</th></tr>
            <c:forEach items="${lines}" var="l">
                <tr><td>${l.lineNo}</td><td>${l.bankCode}</td><td><c:out value="${l.accountNumber}"/></td><td><c:out value="${l.accountName}"/></td>
                    <td class="amount">${l.amount}</td><td><c:out value="${l.reference}"/></td>
                    <td class="${l.status eq 'FAILED' ? 'negative' : ''}">${l.status}<c:if test="${not empty l.error}"><br/><span class="hint"><c:out value="${l.error}"/></span></c:if></td>
                    <td>${l.paymentRef}</td></tr>
            </c:forEach>
        </table>
    </div>
</div>
</body>
</html>
