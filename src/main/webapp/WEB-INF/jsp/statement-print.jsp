<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>Statement ${stmt.accountNumber}</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
    <style>
        body { background: #fff; }
        .sheet { max-width: 900px; margin: 20px auto; }
        .sheet h1 { font-size: 20px; color: #003366; margin-bottom: 2px; }
        .summary td { padding: 2px 12px 2px 0; }
        @media print { .noprint { display: none; } .sheet { margin: 0; } }
    </style>
</head>
<body>
<div class="sheet">
    <p class="noprint"><button onclick="window.print()">Print / save as PDF</button>
        <a href="${pageContext.request.contextPath}/accounts/${stmt.accountNumber}">Back to account</a></p>
    <h1><c:out value="${bankName}"/></h1>
    <p>Account statement</p>
    <table class="summary">
        <tr><td>Account holder</td><td><b><c:out value="${stmt.accountHolder}"/></b></td></tr>
        <tr><td>Account</td><td>${stmt.accountNumber} (${stmt.accountType})</td></tr>
        <tr><td>Period</td><td><fmt:formatDate value="${stmt.fromDate}" pattern="dd/MM/yyyy"/> to <fmt:formatDate value="${stmt.toDate}" pattern="dd/MM/yyyy"/></td></tr>
        <tr><td>Opening balance</td><td class="amount">${stmt.openingBalance}</td></tr>
        <tr><td>Money in</td><td class="amount">${stmt.totalCredits}</td></tr>
        <tr><td>Money out</td><td class="amount">${stmt.totalDebits}</td></tr>
        <tr><td>Closing balance</td><td class="amount"><b>${stmt.closingBalance}</b></td></tr>
    </table>
    <br/>
    <table class="grid">
        <tr><th>Date</th><th>Reference</th><th>Description</th><th class="amount">Out</th><th class="amount">In</th><th class="amount">Balance</th></tr>
        <tr><td></td><td></td><td>Opening balance</td><td></td><td></td><td class="amount">${stmt.openingBalance}</td></tr>
        <c:forEach items="${stmt.lines}" var="l">
            <tr>
                <td><fmt:formatDate value="${l.date}" pattern="dd/MM/yyyy"/></td>
                <td>${l.reference}</td>
                <td><c:out value="${l.description}"/></td>
                <td class="amount">${l.debit}</td>
                <td class="amount">${l.credit}</td>
                <td class="amount">${l.balance}</td>
            </tr>
        </c:forEach>
    </table>
    <p class="hint">${stmt.transactionCount} transactions. Generated <fmt:formatDate value="${stmt.generatedAt}" pattern="dd/MM/yyyy HH:mm"/>.
        Harbor Point Bank, member FDIC.</p>
</div>
</body>
</html>
