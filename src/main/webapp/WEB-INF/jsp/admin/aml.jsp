<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - AML alerts</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<div class="content">
    <h2>AML alerts <span class="hint"><a href="${pageContext.request.contextPath}/admin/aml/cases">cases</a></span></h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="box">
        <table class="grid">
            <tr><th>#</th><th>Raised</th><th>Account</th><th>Rule</th><th class="amount">Amount</th><th>Details</th><th>Status</th><th></th></tr>
            <c:forEach items="${alerts}" var="a">
                <tr>
                    <td>${a.id}</td><td>${a.createdAt}</td><td>${a.accountNumber}</td><td>${a.rule}</td>
                    <td class="amount">${a.amount}</td><td><c:out value="${a.details}"/></td><td>${a.status}</td>
                    <td>
                        <c:if test="${a.status == 'OPEN'}">
                            <form method="post" action="${pageContext.request.contextPath}/admin/aml/${a.id}/review" style="display:inline">
                                <select name="outcome"><option>CLEARED</option><option>ESCALATED</option></select>
                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                <input type="submit" value="Save"/>
                            </form>
                            <form method="post" action="${pageContext.request.contextPath}/admin/aml/${a.id}/escalate" style="display:inline">
                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                <input type="submit" value="Open case"/>
                            </form>
                        </c:if>
                        <c:if test="${not empty a.caseId}"><a href="${pageContext.request.contextPath}/admin/aml/cases/${a.caseId}">case</a></c:if>
                    </td>
                </tr>
            </c:forEach>
            <c:if test="${empty alerts}"><tr><td colspan="8">No alerts.</td></tr></c:if>
        </table>
    </div>
</div>
</body>
</html>
