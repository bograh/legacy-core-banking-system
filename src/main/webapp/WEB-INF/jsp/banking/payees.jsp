<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Online Banking - Payees</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="content">
    <h2>Payees</h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="box">
        <table class="grid">
            <tr><th>Name</th><th>Nickname</th><th>Routing no.</th><th>Account</th><th>Added</th><th></th></tr>
            <c:forEach items="${payees}" var="p">
                <tr>
                    <td><c:out value="${p.accountName}"/></td>
                    <td><c:out value="${p.nickname}"/></td>
                    <td>${p.bankCode}</td>
                    <td><c:out value="${p.accountNumber}"/></td>
                    <td><fmt:formatDate value="${p.createdAt}" pattern="dd/MM/yyyy"/><c:if test="${p.coolingOff}"><br/><span class="hint">new payee: up to 500.00 until <fmt:formatDate value="${p.activeFrom}" pattern="dd/MM/yyyy HH:mm"/></span></c:if></td>
                    <td>
                        <a href="${ctx}/payments?payee=${p.id}">Pay</a> &middot;
                        <a href="${ctx}/payees?edit=${p.id}">Edit</a>
                        <form method="post" action="${ctx}/payees/${p.id}/delete" style="display:inline"
                              onsubmit="return confirm('Delete this payee?')">
                            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                            <input type="submit" value="Delete"/>
                        </form>
                    </td>
                </tr>
            </c:forEach>
            <c:if test="${empty payees}"><tr><td colspan="6">No payees yet.</td></tr></c:if>
        </table>
    </div>

    <div class="row">
        <c:if test="${not empty editing}">
            <div class="box col">
                <h3>Edit payee</h3>
                <form method="post" action="${ctx}/payees/${editing.id}">
                    <table>
                        <tr><td>Name on account</td><td><input name="accountName" value="<c:out value='${editing.accountName}'/>" size="30"/></td></tr>
                        <tr><td>Nickname</td><td><input name="nickname" value="<c:out value='${editing.nickname}'/>" size="20"/></td></tr>
                        <tr><td>Routing number</td><td><input name="bankCode" value="${editing.bankCode}" size="10"/></td></tr>
                        <tr><td>Account number</td><td><input name="accountNumber" value="<c:out value='${editing.accountNumber}'/>" size="20"/></td></tr>
                    </table>
                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                    <input type="submit" value="Save"/> <a href="${ctx}/payees">Cancel</a>
                </form>
            </div>
        </c:if>
        <div class="box col">
            <h3>Add a payee</h3>
            <form method="post" action="${ctx}/payees">
                <table>
                    <tr><td>Name on account</td><td><input name="accountName" size="30"/></td></tr>
                    <tr><td>Nickname</td><td><input name="nickname" size="20"/></td></tr>
                    <tr><td>Routing number</td><td><input name="bankCode" size="10" placeholder="9 digits"/></td></tr>
                    <tr><td>Account number</td><td><input name="accountNumber" size="20"/></td></tr>
                </table>
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                <input type="submit" value="Add payee"/>
            </form>
            <p class="hint">For your security, payments over 500.00 to a new payee are available 24 hours after it is added.
                To pay another Harbor Point Bank account, use a transfer.</p>
        </div>
    </div>
</div>
</body>
</html>
