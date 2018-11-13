<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>Statement ${stmt.accountNumber}</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="common/header.jspf" %>
<div class="content">
    <div class="box">
        <h3>Account statement</h3>
        <p>
            <b><c:out value="${stmt.accountHolder}"/></b><br/>
            Account ${stmt.accountNumber} (${stmt.accountType})<br/>
            Period: <fmt:formatDate value="${stmt.fromDate}" pattern="dd/MM/yyyy"/> -
                    <fmt:formatDate value="${stmt.toDate}" pattern="dd/MM/yyyy"/>
        </p>
        <p>
            Total credits: ${stmt.totalCredits} &nbsp; Total debits: ${stmt.totalDebits} &nbsp;
            Closing balance: <b>${stmt.closingBalance}</b> &nbsp; (${stmt.transactionCount} transactions)
        </p>
        <table class="grid">
            <tr><th>Date</th><th>Reference</th><th>Description</th><th>Counterparty</th>
                <th class="amount">Debit</th><th class="amount">Credit</th><th class="amount">Balance</th></tr>
            <c:forEach items="${stmt.lines}" var="l">
                <tr>
                    <td><fmt:formatDate value="${l.date}" pattern="dd/MM/yyyy"/></td>
                    <td>${l.reference}</td>
                    <td><c:out value="${l.description}"/></td>
                    <td><c:out value="${l.counterparty}"/></td>
                    <td class="amount">${l.debit}</td>
                    <td class="amount">${l.credit}</td>
                    <td class="amount">${l.balance}</td>
                </tr>
            </c:forEach>
        </table>
        <p style="font-size:11px">Generated <fmt:formatDate value="${stmt.generatedAt}" pattern="dd/MM/yyyy HH:mm:ss"/></p>
    </div>
</div>
</body>
</html>
