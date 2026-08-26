<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Till</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<div class="content">
    <h2>My till</h2>
    <%@ include file="../common/messages.jspf" %>
    <c:choose>
        <c:when test="${empty till}">
            <div class="box">
                <h3>Open till</h3>
                <form method="post" action="${pageContext.request.contextPath}/teller/till/open">
                    <table>
                        <tr><td>Till code</td><td><input name="tillCode" size="8" placeholder="101-T01" required/></td></tr>
                        <tr><td>Opening cash</td><td><input name="openingCash" size="10" required/></td></tr>
                    </table>
                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                    <input type="submit" value="Open"/>
                </form>
            </div>
        </c:when>
        <c:otherwise>
            <div class="row">
                <div class="box col">
                    <h3>Till ${till.tillCode} - ${till.businessDate}</h3>
                    <table>
                        <tr><td>Opening cash</td><td class="amount">${till.openingCash}</td></tr>
                        <tr><td>Cash in</td><td class="amount">${till.cashIn}</td></tr>
                        <tr><td>Cash out</td><td class="amount">${till.cashOut}</td></tr>
                        <tr><td>From vault</td><td class="amount">${till.vaultIn}</td></tr>
                        <tr><td>To vault</td><td class="amount">${till.vaultOut}</td></tr>
                        <tr><td><b>Expected cash</b></td><td class="amount"><b>${till.expectedCash}</b></td></tr>
                    </table>
                </div>
                <div class="box col">
                    <h3>Vault transfer</h3>
                    <form method="post" action="${pageContext.request.contextPath}/teller/till/vault">
                        <select name="direction"><option value="IN">From vault</option><option value="OUT">To vault</option></select>
                        <input name="amount" size="10" required/>
                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                        <input type="submit" value="Record"/>
                    </form>
                    <h3>Close till</h3>
                    <form method="post" action="${pageContext.request.contextPath}/teller/till/close">
                        Counted cash <input name="declaredCash" size="10" required/>
                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                        <input type="submit" value="Close" onclick="return confirm('Close till? This cannot be undone.');"/>
                    </form>
                </div>
            </div>
            <div class="box">
                <h3>Movements</h3>
                <table class="grid">
                    <tr><th>Time</th><th>Type</th><th class="amount">Amount</th><th>Reference</th></tr>
                    <c:forEach items="${movements}" var="m">
                        <tr><td>${m.createdAt}</td><td>${m.movementType}</td><td class="amount">${m.amount}</td>
                            <td><c:out value="${m.reference}"/></td></tr>
                    </c:forEach>
                </table>
            </div>
        </c:otherwise>
    </c:choose>
    <% if (request.isUserInRole("ADMIN")) { %>
    <div class="box">
        <h3>All tills today</h3>
        <table class="grid">
            <tr><th>Till</th><th>Teller</th><th>Status</th><th class="amount">Expected</th><th class="amount">Declared</th>
                <th class="amount">Variance</th></tr>
            <c:forEach items="${todaysTills}" var="t">
                <tr><td>${t.tillCode}</td><td>${t.tellerUsername}</td><td>${t.status}</td>
                    <td class="amount">${t.expectedCash}</td><td class="amount">${t.declaredCash}</td>
                    <td class="amount">${t.variance}</td></tr>
            </c:forEach>
        </table>
    </div>
    <% } %>
</div>
</body>
</html>
