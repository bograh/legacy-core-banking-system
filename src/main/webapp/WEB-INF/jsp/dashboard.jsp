<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Dashboard</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="common/header.jspf" %>
<div class="content">
    <h2>Welcome, <c:out value="${username}"/></h2>
    <div class="box">
        <h3><c:choose><c:when test="${staff}">All accounts</c:when><c:otherwise>Your accounts</c:otherwise></c:choose></h3>
        <table class="grid">
            <tr>
                <th>Account</th><th>Type</th><th>Holder</th><th>Status</th><th>Opened</th><th class="amount">Balance</th>
            </tr>
            <c:forEach items="${accounts}" var="a">
                <tr>
                    <td><a href="${pageContext.request.contextPath}/accounts/${a.accountNumber}">${a.accountNumber}</a></td>
                    <td>${a.accountType}</td>
                    <td><c:out value="${a.ownerName}"/></td>
                    <td>${a.status}</td>
                    <td>${a.openedDate}</td>
                    <td class="amount ${a.balance lt 0 ? 'negative' : ''}">${a.formattedBalance}</td>
                </tr>
            </c:forEach>
            <c:if test="${empty accounts}">
                <tr><td colspan="6">No accounts found.</td></tr>
            </c:if>
        </table>
    </div>
</div>
<div class="footer">CBS v4.7 &middot; for internal use only</div>
</body>
</html>
