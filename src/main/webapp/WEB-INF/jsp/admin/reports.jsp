<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Reports</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="content">
    <h2>Reports</h2>
    <form method="get" action="${ctx}/admin/reports" class="box">
        <select name="report">
            <option value="trial" ${report eq 'trial' ? 'selected' : ''}>Trial balance</option>
            <option value="liquidity" ${report eq 'liquidity' ? 'selected' : ''}>Liquidity summary</option>
            <option value="arrears" ${report eq 'arrears' ? 'selected' : ''}>Loan arrears ageing</option>
            <option value="dormant" ${report eq 'dormant' ? 'selected' : ''}>Dormant and unclaimed balances</option>
        </select>
        as of <input type="date" name="asOf" value="${asOf}"/>
        <button type="submit">Show</button>
        <button type="submit" name="format" value="csv">Download CSV</button>
    </form>
    <div class="box">
        <h3><c:out value="${data.title}"/></h3>
        <table class="grid">
            <tr><c:forEach items="${data.columns}" var="col"><th>${col}</th></c:forEach></tr>
            <c:forEach items="${data.rows}" var="row">
                <tr><c:forEach items="${data.columns}" var="col">
                    <td class="${row[col].getClass().simpleName eq 'BigDecimal' or row[col].getClass().simpleName eq 'Long' ? 'amount' : ''}"><c:out value="${row[col]}"/></td>
                </c:forEach></tr>
            </c:forEach>
            <c:if test="${not empty data.totals}">
                <tr><c:forEach items="${data.columns}" var="col"><th class="${data.totals[col].getClass().simpleName eq 'BigDecimal' ? 'amount' : ''}"><c:out value="${data.totals[col]}"/></th></c:forEach></tr>
            </c:if>
            <c:if test="${empty data.rows}"><tr><td colspan="${data.columns.size()}">Nothing to report.</td></tr></c:if>
        </table>
        <c:if test="${report eq 'trial'}"><p class="hint">From GL entries posted by end of day up to the date. Run EOD first for today's figures.</p></c:if>
        <c:if test="${report eq 'dormant'}"><p class="hint">"unclaimed": dormant ${5} years or more with a balance; due for reporting to the state.</p></c:if>
    </div>
</div>
</body>
</html>
