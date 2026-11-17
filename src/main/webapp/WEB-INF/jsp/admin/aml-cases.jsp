<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - AML cases</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="content">
    <h2>AML cases <span class="hint"><a href="${ctx}/admin/aml">alerts</a></span></h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="box">
        <table class="grid">
            <tr><th>Case</th><th>Opened</th><th>Account</th><th>Customer</th><th>Investigator</th><th>Status</th><th>Outcome</th></tr>
            <c:forEach items="${cases}" var="k">
                <tr><td><a href="${ctx}/admin/aml/cases/${k.id}">${k.caseRef}</a></td><td>${k.openedAt.toLocalDate()} ${k.openedBy}</td>
                    <td><a href="${ctx}/teller/accounts/${k.accountNumber}">${k.accountNumber}</a></td><td><c:out value="${k.customerName}"/></td>
                    <td>${k.assignedTo}</td><td>${k.status}</td><td><c:out value="${k.outcome}"/></td></tr>
            </c:forEach>
            <c:if test="${empty cases}"><tr><td colspan="7">No cases. Escalate an alert to open one.</td></tr></c:if>
        </table>
    </div>
</div>
</body>
</html>
