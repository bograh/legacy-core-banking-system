<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Online Banking - Term deposits</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="content">
    <h2>Term deposits</h2>
    <%@ include file="../common/messages.jspf" %>
    <c:forEach items="${deposits}" var="row">
        <c:set var="td" value="${row.td}"/>
        <div class="box">
            <h3>${td.depositNumber} <span class="hint">${td.status}</span></h3>
            <p>${td.principal} for ${td.termMonths} months at <fmt:formatNumber value="${td.annualRate}" type="percent" minFractionDigits="2"/>,
                from <fmt:formatDate value="${td.startDate}" pattern="dd/MM/yyyy"/> to <fmt:formatDate value="${td.maturityDate}" pattern="dd/MM/yyyy"/>.
                <c:if test="${not empty td.interestPaid}">Interest paid ${td.interestPaid}.</c:if></p>
            <c:if test="${td.status eq 'ACTIVE'}">
                <div class="row">
                    <div class="col">
                        <form method="post" action="${ctx}/deposits/${td.depositNumber}/instruction">
                            At maturity <select name="atMaturity">
                                <option value="RENEW" ${td.autoRenew ? 'selected' : ''}>renew for another ${td.termMonths} months</option>
                                <option value="PAYOUT" ${td.autoRenew ? '' : 'selected'}>pay out</option>
                            </select> to <select name="payoutAccount">
                                <c:forEach items="${accounts}" var="a"><option value="${a.accountNumber}" ${a.accountNumber eq td.payoutAccount.accountNumber ? 'selected' : ''}>${a.accountNumber}</option></c:forEach>
                            </select>
                            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                            <input type="submit" value="Save"/>
                        </form>
                        <p class="hint">Interest at maturity: ${row.quote.interestAtMaturity}. A renewal uses the rate on the day it renews.</p>
                    </div>
                    <div class="col">
                        <c:choose>
                            <c:when test="${not empty row.pendingBreak}"><p>Early break requested; waiting for the bank to confirm.</p></c:when>
                            <c:otherwise>
                                <p>Breaking today pays <b>${row.quote.total}</b> (interest ${row.quote.interest} at
                                    <fmt:formatNumber value="${row.quote.rate}" type="percent" minFractionDigits="2"/>).</p>
                                <form method="post" action="${ctx}/deposits/${td.depositNumber}/break" onsubmit="return confirm('Ask to break this deposit early?')">
                                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                    <input type="submit" value="Ask to break early"/>
                                </form>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </div>
            </c:if>
        </div>
    </c:forEach>
    <c:if test="${empty deposits}"><div class="box">No term deposits.</div></c:if>
    <div class="box">
        <h3>Open a term deposit</h3>
        <form method="post" action="${ctx}/deposits">
            From <select name="accountNumber"><c:forEach items="${accounts}" var="a"><option value="${a.accountNumber}">${a.accountNumber} (${a.balance})</option></c:forEach></select>
            amount <input name="amount" size="10" placeholder="min 1000.00"/>
            for <select name="termMonths"><c:forEach items="${rates}" var="r"><option value="${r.key}">${r.key} months at <fmt:formatNumber value="${r.value}" type="percent" minFractionDigits="2"/></option></c:forEach></select>
            <label><input type="checkbox" name="autoRenew" value="true"/> renew at maturity</label>
            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
            <input type="submit" value="Open"/>
        </form>
    </div>
</div>
</body>
</html>
