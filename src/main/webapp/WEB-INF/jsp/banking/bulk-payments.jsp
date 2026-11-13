<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB - Bulk payments</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="content">
    <h2>Bulk payments</h2>
    <%@ include file="../common/messages.jspf" %>
    <c:if test="${not staff}">
        <div class="box">
            <h3>Upload a payment file</h3>
            <form method="post" action="${ctx}/bulk-payments?${_csrf.parameterName}=${_csrf.token}" enctype="multipart/form-data">
                Pay from <select name="fromAccount"><c:forEach items="${accounts}" var="a"><option value="${a.accountNumber}">${a.accountNumber} ${a.accountType} (${a.balance})</option></c:forEach></select>
                <input type="file" name="file" accept=".csv,text/csv"/>
                <input type="submit" value="Upload"/>
            </form>
            <p class="hint">CSV, one payment per line: routing number, account number, name, amount, reference. Up to 500 payments.
                Use routing number 011000015 for Harbor Point Bank accounts. Fee 0.50 per external payment.
                Every file is checked by the bank before it is paid; make sure the account has enough money for the whole file.</p>
        </div>
    </c:if>
    <div class="box">
        <table class="grid">
            <tr><th>File</th><th>Uploaded</th><th>From</th><th>Name</th><th>Payments</th><th class="amount">Total</th><th>Status</th></tr>
            <c:forEach items="${batches}" var="b">
                <tr><td><a href="${ctx}/bulk-payments/${b.batchRef}">${b.batchRef}</a></td>
                    <td><fmt:formatDate value="${b.createdAt}" pattern="dd/MM/yyyy HH:mm"/> ${b.createdBy}</td>
                    <td>${b.account.accountNumber}</td><td><c:out value="${b.fileName}"/></td><td>${b.lineCount}</td>
                    <td class="amount">${b.totalAmount}</td><td>${b.status}</td></tr>
            </c:forEach>
            <c:if test="${empty batches}"><tr><td colspan="7">No files.</td></tr></c:if>
        </table>
    </div>
</div>
</body>
</html>
