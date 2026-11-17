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
        <c:if test="${staff and totalPages > 1}">
            <c:set var="base" value="${pageContext.request.contextPath}/dashboard?page="/>
            <p class="pager">
                <c:choose>
                    <c:when test="${page > 0}"><a href="${base}0">&laquo; First</a> &middot; <a href="${base}${page - 1}">&lsaquo; Previous</a></c:when>
                    <c:otherwise>&laquo; First &middot; &lsaquo; Previous</c:otherwise>
                </c:choose>
                &nbsp; ${firstRow}&ndash;${lastRow} of <fmt:formatNumber value="${totalAccounts}"/> &middot; page ${page + 1} of <fmt:formatNumber value="${totalPages}"/> &nbsp;
                <c:choose>
                    <c:when test="${page + 1 < totalPages}"><a href="${base}${page + 1}">Next &rsaquo;</a> &middot; <a href="${base}${totalPages - 1}">Last &raquo;</a></c:when>
                    <c:otherwise>Next &rsaquo; &middot; Last &raquo;</c:otherwise>
                </c:choose>
            </p>
        </c:if>
    </div>

    <c:if test="${not staff}">
        <div class="box">
            <h3>Loans</h3>
            <table class="grid">
                <tr><th>Loan</th><th>Product</th><th class="amount">Principal</th><th class="amount">Instalment</th>
                    <th class="amount">Outstanding</th><th>Status</th></tr>
                <c:forEach items="${loans}" var="l">
                    <tr><td>${l.loanNumber}</td><td>${l.product}</td><td class="amount">${l.principal}</td>
                        <td class="amount">${l.monthlyInstallment}</td><td class="amount">${l.outstandingPrincipal}</td>
                        <td>${l.status}</td></tr>
                </c:forEach>
                <c:if test="${empty loans}"><tr><td colspan="6">No loans.</td></tr></c:if>
            </table>
        </div>
        <div class="box">
            <h3>Term deposits</h3>
            <table class="grid">
                <tr><th>Deposit</th><th class="amount">Principal</th><th>Rate</th><th>Term</th><th>Matures</th><th>Status</th></tr>
                <c:forEach items="${termDeposits}" var="td">
                    <tr><td>${td.depositNumber}</td><td class="amount">${td.principal}</td><td>${td.annualRate}</td>
                        <td>${td.termMonths}m</td><td>${td.maturityDate}</td><td>${td.status}</td></tr>
                </c:forEach>
                <c:if test="${empty termDeposits}"><tr><td colspan="6">No term deposits.</td></tr></c:if>
            </table>
        </div>
        <div class="box">
            <h3>Cards</h3>
            <table class="grid">
                <tr><th>Card</th><th>Account</th><th>Expiry</th><th class="amount">Daily limit</th><th>Status</th></tr>
                <c:forEach items="${cards}" var="c">
                    <tr><td>${c.maskedNumber}</td><td>${c.accountNumber}</td><td>${c.expiry}</td>
                        <td class="amount">${c.dailyLimit}</td><td>${c.status}</td></tr>
                </c:forEach>
                <c:if test="${empty cards}"><tr><td colspan="5">No cards.</td></tr></c:if>
            </table>
        </div>
    </c:if>
</div>
<div class="footer">CBS v4.7 &middot; for internal use only</div>
</body>
</html>
