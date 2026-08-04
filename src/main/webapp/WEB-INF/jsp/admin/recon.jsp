<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Reconciliation</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<div class="content">
    <h2>Daily reconciliation</h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="box">
        <form method="post" action="${pageContext.request.contextPath}/admin/recon/run">
            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
            <input type="submit" value="Run reconciliation for today"/>
        </form>
        <p class="hint">Runs automatically at 23:50 after end of day. Re-running replaces today's open breaks.</p>
    </div>
    <div class="box">
        <h3>Open breaks (${openCount})</h3>
        <c:if test="${openCount gt 200}"><p class="hint">Showing the first 200.</p></c:if>
        <table class="grid">
            <tr><th>#</th><th>Date</th><th>Check</th><th>Item</th><th class="amount">Expected</th>
                <th class="amount">Actual</th><th class="amount">Difference</th><th>Details</th><th></th></tr>
            <c:forEach items="${breaks}" var="b">
                <tr><td>${b.id}</td><td>${b.businessDate}</td><td>${b.checkType}</td><td><c:out value="${b.itemRef}"/></td>
                    <td class="amount">${b.expected}</td><td class="amount">${b.actual}</td>
                    <td class="amount">${b.difference}</td><td><c:out value="${b.details}"/></td>
                    <td>
                        <form method="post" action="${pageContext.request.contextPath}/admin/recon/breaks/${b.id}/resolve">
                            <input name="note" size="18" placeholder="Resolution note" required/>
                            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                            <input type="submit" value="Resolve"/>
                        </form>
                    </td></tr>
            </c:forEach>
        </table>
    </div>
    <div class="box">
        <h3>Recent runs</h3>
        <table class="grid">
            <tr><th>Business date</th><th>Started</th><th>Completed</th><th class="amount">Checks</th>
                <th class="amount">Breaks</th><th>Status</th><th>By</th></tr>
            <c:forEach items="${runs}" var="r">
                <tr><td>${r.businessDate}</td><td>${r.startedAt}</td><td>${r.completedAt}</td>
                    <td class="amount">${r.checksRun}</td><td class="amount">${r.breaksFound}</td>
                    <td>${r.status}</td><td>${r.runBy}</td></tr>
            </c:forEach>
        </table>
    </div>
</div>
</body>
</html>
