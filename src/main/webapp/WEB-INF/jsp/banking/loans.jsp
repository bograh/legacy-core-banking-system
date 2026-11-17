<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Online Banking - Loans</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="content">
    <h2>Loans</h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="box">
        <table class="grid">
            <tr><th>Loan</th><th>Product</th><th>Applied</th><th class="amount">Principal</th><th>Term</th>
                <th class="amount">Instalment</th><th class="amount">Outstanding</th><th>Status</th></tr>
            <c:forEach items="${loans}" var="l">
                <tr><td><a href="${ctx}/loans/${l.loanNumber}">${l.loanNumber}</a></td><td><c:out value="${l.product.name}"/></td>
                    <td><fmt:formatDate value="${l.appliedDate}" pattern="dd/MM/yyyy"/></td>
                    <td class="amount">${l.principal}</td><td>${l.termMonths}m</td><td class="amount">${l.monthlyInstallment}</td>
                    <td class="amount">${l.outstandingPrincipal}</td><td>${l.status}</td></tr>
            </c:forEach>
            <c:if test="${empty loans}"><tr><td colspan="8">No loans.</td></tr></c:if>
        </table>
    </div>
    <div class="row">
        <div class="box col">
            <h3>Apply for a loan</h3>
            <form method="post" action="${ctx}/loans/apply">
                <table>
                    <tr><td>Product</td><td><select name="productCode">
                        <c:forEach items="${products}" var="p">
                            <option value="${p.code}" ${p.code eq application.productCode ? 'selected' : ''}><c:out value="${p.name}"/>
                                (<fmt:formatNumber value="${p.annualRate}" type="percent" minFractionDigits="2"/>, up to ${p.maxAmount}, ${p.maxTermMonths} months)</option>
                        </c:forEach>
                    </select></td></tr>
                    <tr><td>Amount</td><td><input name="amount" size="10" value="${application.amount}"/></td></tr>
                    <tr><td>Term (months)</td><td><input name="termMonths" size="4" value="${application.termMonths gt 0 ? application.termMonths : ''}"/></td></tr>
                    <tr><td>Pay into</td><td><select name="accountNumber">
                        <c:forEach items="${accounts}" var="a"><option value="${a.accountNumber}" ${a.accountNumber eq application.accountNumber ? 'selected' : ''}>${a.accountNumber} ${a.accountType}</option></c:forEach>
                    </select></td></tr>
                    <tr><td>Purpose</td><td><input name="purpose" size="30" maxlength="200" value="<c:out value='${application.purpose}'/>"/></td></tr>
                </table>
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                <input type="submit" name="preview" value="See repayments"/>
                <input type="submit" value="Apply"/>
            </form>
        </div>
        <c:if test="${not empty preview}">
            <div class="box col">
                <h3>Your repayments</h3>
                <table>
                    <tr><td>Borrow</td><td class="amount">${preview.amount}</td></tr>
                    <tr><td>Rate</td><td class="amount"><fmt:formatNumber value="${preview.annualRate}" type="percent" minFractionDigits="2"/> p.a. fixed</td></tr>
                    <tr><td>${preview.months} monthly payments of</td><td class="amount"><b>${preview.monthlyInstallment}</b></td></tr>
                    <tr><td>Total to repay</td><td class="amount">${preview.totalRepayable}</td></tr>
                    <tr><td>Total interest</td><td class="amount">${preview.totalInterest}</td></tr>
                </table>
                <p class="hint">First payment one month after the loan is paid out. Late payments are charged the product's late fee.
                    You can pay the loan off early; a fee of 1% of the principal repaid early applies unless 3 or fewer payments remain.</p>
            </div>
        </c:if>
    </div>
</div>
</body>
</html>
