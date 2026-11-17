<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Teller</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<div class="content">
    <h2>Teller workstation</h2>
    <%@ include file="../common/messages.jspf" %>
    <p>
        <c:choose>
            <c:when test="${empty till}"><a href="${pageContext.request.contextPath}/teller/till">No till open - open your till</a></c:when>
            <c:otherwise>Till <b>${till.tillCode}</b> open. Expected cash ${till.expectedCash}
                (<a href="${pageContext.request.contextPath}/teller/till">till</a>)</c:otherwise>
        </c:choose>
    </p>
    <c:if test="${pendingApprovals gt 0}">
        <p><a href="${pageContext.request.contextPath}/teller/approvals">${pendingApprovals} request(s) awaiting approval</a></p>
    </c:if>
    <form method="get" action="${pageContext.request.contextPath}/teller/accounts" class="box">
        Find account <input name="q" size="14" placeholder="account number"/>
        <input type="submit" value="Open"/>
        <span class="hint">&nbsp; freeze, holds, closure, overdraft and cards</span>
    </form>

    <div class="row">
        <div class="box col">
            <h3>Cash deposit</h3>
            <form method="post" action="${pageContext.request.contextPath}/teller/deposit">
                <table>
                    <tr><td>Account</td><td><input name="accountNumber" size="12" required/></td></tr>
                    <tr><td>Amount</td><td><input name="amount" size="10" required/></td></tr>
                    <tr><td>Remarks</td><td><input name="remarks" size="30"/></td></tr>
                </table>
                <input type="hidden" name="channel" value="BRANCH"/>
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                <input type="submit" value="Deposit"/>
            </form>
        </div>
        <div class="box col">
            <h3>Cash withdrawal</h3>
            <form method="post" action="${pageContext.request.contextPath}/teller/withdraw">
                <table>
                    <tr><td>Account</td><td><input name="accountNumber" size="12" required/></td></tr>
                    <tr><td>Amount</td><td><input name="amount" size="10" required/></td></tr>
                    <tr><td>Remarks</td><td><input name="remarks" size="30"/></td></tr>
                </table>
                <p class="hint">Withdrawals of 5,000.00 or more need a second approver.</p>
                <input type="hidden" name="channel" value="BRANCH"/>
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                <input type="submit" value="Withdraw"/>
            </form>
        </div>
        <div class="box col">
            <h3>Transfer</h3>
            <form method="post" action="${pageContext.request.contextPath}/teller/transfer">
                <table>
                    <tr><td>From</td><td><input name="fromAccount" size="12" required/></td></tr>
                    <tr><td>To</td><td><input name="toAccount" size="12" required/></td></tr>
                    <tr><td>Amount</td><td><input name="amount" size="10" required/></td></tr>
                    <tr><td>Remarks</td><td><input name="remarks" size="30"/></td></tr>
                </table>
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                <input type="submit" value="Transfer"/>
            </form>
        </div>
    </div>
    <div class="box">
        <h3>Reverse a transaction</h3>
        <form method="post" action="${pageContext.request.contextPath}/teller/reversals">
            Reference <input name="reference" size="22" required/>
            Reason <input name="reason" size="40" required/>
            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
            <input type="submit" value="Request reversal"/>
        </form>
        <p class="hint">Deposits, withdrawals, transfers (both legs) and fees from the last 30 days. A second member
            of staff must approve.</p>
    </div>
</div>
</body>
</html>
