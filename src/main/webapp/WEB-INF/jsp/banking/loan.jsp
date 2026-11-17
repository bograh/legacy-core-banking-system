<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB - Loan ${loan.loanNumber}</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="base" value="${ctx}${staff ? '/teller' : ''}/loans/${loan.loanNumber}"/>
<div class="content">
    <h2>Loan ${loan.loanNumber} <span class="hint"><c:out value="${loan.product.name}"/></span></h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="row">
        <div class="box col">
            <h3>Details</h3>
            <table>
                <c:if test="${staff}"><tr><td>Customer</td><td><a href="${ctx}/teller/customers/${loan.customer.id}"><c:out value="${loan.customer.fullName}"/></a></td></tr></c:if>
                <tr><td>Status</td><td><b>${loan.status}</b></td></tr>
                <tr><td>Principal</td><td class="amount">${loan.principal}</td></tr>
                <tr><td>Rate</td><td class="amount"><fmt:formatNumber value="${loan.annualRate}" type="percent" minFractionDigits="2"/></td></tr>
                <tr><td>Term</td><td class="amount">${loan.termMonths} months</td></tr>
                <tr><td>Instalment</td><td class="amount">${loan.monthlyInstallment}</td></tr>
                <tr><td>Outstanding principal</td><td class="amount">${loan.outstandingPrincipal}</td></tr>
                <tr><td>Account</td><td>${loan.account.accountNumber}</td></tr>
                <tr><td>Paid out</td><td>${loan.disbursedDate}</td></tr>
                <c:if test="${not empty loan.closedDate}"><tr><td>Closed</td><td>${loan.closedDate}</td></tr></c:if>
                <c:if test="${not empty loan.purpose}"><tr><td>Purpose</td><td><c:out value="${loan.purpose}"/></td></tr></c:if>
            </table>
        </div>
        <c:if test="${loan.status eq 'ACTIVE'}">
            <div class="box col">
                <h3>Make a payment</h3>
                <form method="post" action="${base}/repay">
                    Amount <input name="amount" size="10"/> from <select name="fromAccount">
                        <c:forEach items="${accounts}" var="a"><option value="${a.accountNumber}" ${a.accountNumber eq loan.account.accountNumber ? 'selected' : ''}>${a.accountNumber}</option></c:forEach>
                    </select>
                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                    <input type="submit" value="Pay"/>
                </form>
                <p class="hint">Payments go to the oldest unpaid instalment first.</p>
            </div>
            <c:if test="${not empty quote}">
                <div class="box col">
                    <h3>Pay off early</h3>
                    <form method="get" action="${base}">Settlement date <input type="date" name="payoffDate" value="${quote.settlementDate}"/>
                        <input type="submit" value="Quote"/></form>
                    <table>
                        <tr><td>Instalments due and unpaid</td><td class="amount">${quote.arrears}</td></tr>
                        <tr><td>Principal not yet due</td><td class="amount">${quote.principal}</td></tr>
                        <tr><td>Interest since ${quote.interestFrom} (${quote.interestDays} days)</td><td class="amount">${quote.interest}</td></tr>
                        <tr><td>Early repayment fee</td><td class="amount">${quote.earlyRepaymentFee}</td></tr>
                        <tr><td><b>To pay off on ${quote.settlementDate}</b></td><td class="amount"><b>${quote.total}</b></td></tr>
                    </table>
                    <form method="post" action="${base}/payoff" onsubmit="return confirm('Pay off the loan today?')">
                        From <select name="fromAccount">
                            <c:forEach items="${accounts}" var="a"><option value="${a.accountNumber}" ${a.accountNumber eq loan.account.accountNumber ? 'selected' : ''}>${a.accountNumber}</option></c:forEach>
                        </select>
                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                        <input type="submit" value="Pay off today"/>
                    </form>
                    <p class="hint">Paying off today uses today's quote.</p>
                </div>
            </c:if>
        </c:if>
    </div>
    <div class="box">
        <h3>Schedule</h3>
        <table class="grid">
            <tr><th>#</th><th>Due</th><th class="amount">Principal</th><th class="amount">Interest</th><th class="amount">Total</th>
                <th class="amount">Late fee</th><th class="amount">Paid</th><th>Status</th></tr>
            <c:forEach items="${schedule}" var="i">
                <tr><td>${i.installmentNo}</td><td>${i.dueDate}</td><td class="amount">${i.principalDue}</td><td class="amount">${i.interestDue}</td>
                    <td class="amount">${i.totalDue}</td><td class="amount">${i.lateFee}</td><td class="amount">${i.paidAmount}</td>
                    <td class="${i.status eq 'OVERDUE' ? 'negative' : ''}">${i.status}</td></tr>
            </c:forEach>
            <c:if test="${empty schedule}"><tr><td colspan="8">The schedule is created when the loan is paid out.</td></tr></c:if>
        </table>
    </div>
</div>
</body>
</html>
