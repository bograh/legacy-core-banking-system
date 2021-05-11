<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Audit</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<div class="content">
    <div class="box">
        <h3>Interest runs</h3>
        <table class="grid">
            <tr><th>Period</th><th>Started</th><th>Completed</th><th>Accounts</th><th class="amount">Total</th><th>By</th></tr>
            <c:forEach items="${runs}" var="r">
                <tr><td>${r.period}</td><td>${r.startedAt}</td><td>${r.completedAt}</td>
                    <td>${r.accountsProcessed}</td><td class="amount">${r.totalInterest}</td><td>${r.triggeredBy}</td></tr>
            </c:forEach>
        </table>
    </div>
    <div class="box">
        <h3>Recent audit events (last 100)</h3>
        <table class="grid">
            <tr><th>When</th><th>User</th><th>Action</th><th>Entity</th><th>Details</th></tr>
            <c:forEach items="${entries}" var="e">
                <tr>
                    <td>${e.timestamp}</td>
                    <td>${e.username}</td>
                    <td>${e.action}</td>
                    <td>${e.entityType} #${e.entityId}</td>
                    <td><c:out value="${e.details}"/></td>
                </tr>
            </c:forEach>
        </table>
    </div>
</div>
</body>
</html>
