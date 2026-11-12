<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Customer ${customer.customerNumber}</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="content">
    <h2><c:out value="${customer.fullName}"/> <span class="hint">${customer.customerNumber}</span></h2>
    <%@ include file="../common/messages.jspf" %>

    <div class="row">
        <div class="box col">
            <h3>Customer</h3>
            <table>
                <tr><td>Customer no.</td><td>${customer.customerNumber}</td></tr>
                <tr><td>Email</td><td><c:out value="${customer.email}"/></td></tr>
                <tr><td>Phone</td><td><c:out value="${customer.phone}"/></td></tr>
                <tr><td>Online banking login</td><td><c:out value="${customer.username}"/></td></tr>
                <tr><td>Date of birth</td><td><fmt:formatDate value="${customer.dateOfBirth}" pattern="dd/MM/yyyy"/></td></tr>
                <tr><td>Customer since</td><td><fmt:formatDate value="${customer.createdDate}" pattern="dd/MM/yyyy"/></td></tr>
            </table>
        </div>
        <div class="box col">
            <h3>KYC</h3>
            <p>Status: <b>${customer.kycStatus}</b></p>
            <c:choose>
                <c:when test="${not empty kycRequest}">
                    <p>Verification awaiting approval (<a href="${ctx}/teller/approvals">request #${kycRequest.id}</a>,
                        submitted by ${kycRequest.makerUsername}).</p>
                </c:when>
                <c:when test="${customer.kycStatus ne 'VERIFIED'}">
                    <form method="post" action="${ctx}/teller/customers/${customer.id}/kyc">
                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                        <input type="submit" value="Submit for KYC verification"/>
                    </form>
                    <p class="hint">Once the ID and address documents are on file. A second officer approves.</p>
                </c:when>
            </c:choose>
        </div>
        <c:if test="${customer.kycStatus eq 'VERIFIED'}">
            <div class="box col">
                <h3>Open an account</h3>
                <form method="post" action="${ctx}/teller/customers/${customer.id}/accounts">
                    <table>
                        <tr><td>Type</td><td><select name="accountType">
                            <option value="SAVINGS">Savings</option>
                            <option value="CURRENT">Current</option>
                        </select></td></tr>
                        <tr><td>Opening deposit</td><td><input name="initialDeposit" size="10"/></td></tr>
                        <tr><td>Overdraft (current)</td><td><input name="overdraftLimit" size="10" placeholder="500.00"/></td></tr>
                    </table>
                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                    <input type="submit" value="Open account"/>
                </form>
            </div>
        </c:if>
    </div>

    <div class="box">
        <h3>Accounts</h3>
        <table class="grid">
            <tr><th>Account</th><th>Type</th><th>Status</th><th>Opened</th><th class="amount">Balance</th>
                <th class="amount">Available</th></tr>
            <c:forEach items="${accounts}" var="a">
                <tr><td><a href="${ctx}/teller/accounts/${a.accountNumber}">${a.accountNumber}</a></td><td>${a.accountType}</td>
                    <td>${a.status}</td><td>${a.openedDate}</td>
                    <td class="amount ${a.balance lt 0 ? 'negative' : ''}">${a.formattedBalance}</td>
                    <td class="amount">${a.availableBalance}</td></tr>
            </c:forEach>
            <c:if test="${empty accounts}"><tr><td colspan="6">No accounts.</td></tr></c:if>
        </table>
    </div>

    <div class="row">
        <div class="box col">
            <h3>Cards</h3>
            <table class="grid">
                <tr><th>Card</th><th>Account</th><th>Expiry</th><th>Status</th></tr>
                <c:forEach items="${cards}" var="card">
                    <tr><td>${card.maskedNumber}</td><td>${card.account.accountNumber}</td><td>${card.expiry}</td>
                        <td>${card.status}</td></tr>
                </c:forEach>
                <c:if test="${empty cards}"><tr><td colspan="4">No cards.</td></tr></c:if>
            </table>
        </div>
        <div class="box col">
            <h3>Loans</h3>
            <table class="grid">
                <tr><th>Loan</th><th>Product</th><th class="amount">Principal</th><th class="amount">Outstanding</th><th>Status</th></tr>
                <c:forEach items="${loans}" var="l">
                    <tr><td><a href="${ctx}/teller/loans/${l.loanNumber}">${l.loanNumber}</a></td><td><c:out value="${l.product.name}"/></td><td class="amount">${l.principal}</td>
                        <td class="amount">${l.outstandingPrincipal}</td><td>${l.status}</td></tr>
                </c:forEach>
                <c:if test="${empty loans}"><tr><td colspan="5">No loans.</td></tr></c:if>
            </table>
        </div>
        <div class="box col">
            <h3>Term deposits</h3>
            <table class="grid">
                <tr><th>Deposit</th><th class="amount">Principal</th><th>Rate</th><th>Matures</th><th>Status</th><th></th></tr>
                <c:forEach items="${termDeposits}" var="td">
                    <tr><td>${td.depositNumber}</td><td class="amount">${td.principal}</td><td>${td.annualRate}</td>
                        <td><fmt:formatDate value="${td.maturityDate}" pattern="dd/MM/yyyy"/></td><td>${td.status}</td>
                        <td><c:if test="${td.status eq 'ACTIVE'}">
                            <form method="post" action="${ctx}/teller/deposits/${td.depositNumber}/break" onsubmit="return confirm('Request early break? A second officer approves.')">
                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                <input type="submit" value="Break early"/>
                            </form></c:if></td></tr>
                </c:forEach>
                <c:if test="${empty termDeposits}"><tr><td colspan="6">No term deposits.</td></tr></c:if>
            </table>
        </div>
    </div>
</div>
</body>
</html>
