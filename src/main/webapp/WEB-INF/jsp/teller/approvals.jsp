<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Approvals</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<div class="content">
    <h2>Approval queue</h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="box">
        <h3>Awaiting approval</h3>
        <table class="grid">
            <tr><th>#</th><th>Submitted</th><th>Type</th><th>Account</th><th>Summary</th><th>Maker</th><th class="amount">Amount</th><th></th></tr>
            <c:forEach items="${pending}" var="r">
                <tr>
                    <td>${r.id}</td>
                    <td><fmt:formatDate value="${r.createdAt}" pattern="dd/MM/yyyy HH:mm"/></td>
                    <td>${r.requestType}</td>
                    <td><c:if test="${not empty r.accountNumber}"><a href="${pageContext.request.contextPath}/teller/accounts/${r.accountNumber}">${r.accountNumber}</a></c:if></td>
                    <td><c:out value="${r.summary}"/></td>
                    <td>${r.makerUsername}</td>
                    <td class="amount">${r.amount}</td>
                    <td>
                        <form method="post" action="${pageContext.request.contextPath}/teller/approvals/${r.id}/approve" style="display:inline">
                            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                            <input type="submit" value="Approve"/>
                        </form>
                        <form method="post" action="${pageContext.request.contextPath}/teller/approvals/${r.id}/reject" style="display:inline">
                            <input name="comment" size="12" placeholder="reason"/>
                            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                            <input type="submit" value="Reject"/>
                        </form>
                    </td>
                </tr>
            </c:forEach>
            <c:if test="${empty pending}"><tr><td colspan="8">Nothing waiting.</td></tr></c:if>
        </table>
    </div>
    <div class="box">
        <h3>Recent decisions</h3>
        <table class="grid">
            <tr><th>#</th><th>Type</th><th>Summary</th><th>Maker</th><th>Checker</th><th>Status</th></tr>
            <c:forEach items="${recent}" var="r">
                <tr><td>${r.id}</td><td>${r.requestType}</td><td><c:out value="${r.summary}"/></td>
                    <td>${r.makerUsername}</td><td>${r.checkerUsername}</td><td>${r.status}</td></tr>
            </c:forEach>
        </table>
    </div>
</div>
</body>
</html>
