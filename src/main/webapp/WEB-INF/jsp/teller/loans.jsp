<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Loans</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="content">
    <h2>Loans</h2>
    <%@ include file="../common/messages.jspf" %>
    <p><c:forEach items="${['APPLIED','ACTIVE','CLOSED','REJECTED','ALL']}" var="s">
        <c:choose><c:when test="${s eq status}"><b>${s}</b></c:when><c:otherwise><a href="${ctx}/teller/loans?status=${s}">${s}</a></c:otherwise></c:choose> &nbsp;
    </c:forEach> &nbsp; <span class="hint">${total} loans<c:if test="${total gt 200}">, newest 200 shown</c:if></span></p>
    <div class="box">
        <table class="grid">
            <tr><th>Loan</th><th>Customer</th><th>Product</th><th>Applied</th><th class="amount">Principal</th><th>Term</th>
                <th class="amount">Outstanding</th><th>Status</th></tr>
            <c:forEach items="${loans}" var="l">
                <tr><td><a href="${ctx}/teller/loans/${l.loanNumber}">${l.loanNumber}</a></td>
                    <td><a href="${ctx}/teller/customers/${l.customer.id}"><c:out value="${l.customer.fullName}"/></a></td>
                    <td>${l.product.code}</td><td><fmt:formatDate value="${l.appliedDate}" pattern="dd/MM/yyyy"/></td>
                    <td class="amount">${l.principal}</td><td>${l.termMonths}m</td><td class="amount">${l.outstandingPrincipal}</td><td>${l.status}</td></tr>
            </c:forEach>
            <c:if test="${empty loans}"><tr><td colspan="8">None.</td></tr></c:if>
        </table>
        <p class="hint">Applications are approved or rejected in <a href="${ctx}/teller/approvals">Approvals</a>.</p>
    </div>
</div>
</body>
</html>
