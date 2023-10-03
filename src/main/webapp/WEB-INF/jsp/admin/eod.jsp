<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - End of day</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<div class="content">
    <h2>End of day &amp; general ledger</h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="box">
        <form method="post" action="${pageContext.request.contextPath}/admin/eod/run">
            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
            <input type="submit" value="Run end of day now" onclick="return confirm('Run EOD for today?');"/>
        </form>
    </div>
    <div class="box">
        <h3>Deposits reconciliation - ${recon.date}</h3>
        <table>
            <tr><td>Ledger transactions today</td><td class="amount">${recon.ledgerTransactions}</td></tr>
            <tr><td>Net movement (customer ledger)</td><td class="amount">${recon.ledgerNetMovement}</td></tr>
            <tr><td>Net movement (GL 2000)</td><td class="amount">${recon.glNetMovement}</td></tr>
            <tr><td><b>Difference</b></td><td class="amount"><b>${recon.difference}</b></td></tr>
            <tr><td>Unposted transactions</td><td class="amount">${recon.unpostedTransactions}</td></tr>
        </table>
    </div>
    <div class="box">
        <h3>Trial balance as of ${tb.asOf}</h3>
        <table class="grid">
            <tr><th>GL</th><th>Name</th><th class="amount">Debit</th><th class="amount">Credit</th><th class="amount">Net</th></tr>
            <c:forEach items="${tb.accounts}" var="r">
                <tr><td>${r.glCode}</td><td>${r.name}</td><td class="amount">${r.debit}</td>
                    <td class="amount">${r.credit}</td><td class="amount">${r.net}</td></tr>
            </c:forEach>
            <tr><th colspan="2">Total</th><th class="amount">${tb.totalDebits}</th><th class="amount">${tb.totalCredits}</th>
                <th>${tb.balanced ? 'BALANCED' : 'OUT OF BALANCE'}</th></tr>
        </table>
    </div>
    <div class="box">
        <h3>Recent runs</h3>
        <table class="grid">
            <tr><th>Business date</th><th>Started</th><th>Completed</th><th class="amount">Posted</th><th>By</th></tr>
            <c:forEach items="${runs}" var="r">
                <tr><td>${r.businessDate}</td><td>${r.startedAt}</td><td>${r.completedAt}</td>
                    <td class="amount">${r.transactionsPosted}</td><td>${r.runBy}</td></tr>
            </c:forEach>
        </table>
    </div>
</div>
</body>
</html>
