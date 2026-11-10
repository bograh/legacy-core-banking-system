<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Online Banking - Standing orders</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="content">
    <h2>Standing orders</h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="box">
        <table class="grid">
            <tr><th>#</th><th>From</th><th>To</th><th class="amount">Amount</th><th>Day</th><th>Next payment</th>
                <th>Ends</th><th>Last paid</th><th>Status</th><th></th></tr>
            <c:forEach items="${orders}" var="so">
                <tr>
                    <td>${so.id}</td>
                    <td>${so.fromAccount.accountNumber}</td>
                    <td><c:choose>
                        <c:when test="${not empty so.beneficiary}"><c:out value="${so.beneficiary.accountName}"/></c:when>
                        <c:otherwise>HPB ${so.toAccountNumber}</c:otherwise>
                    </c:choose><c:if test="${not empty so.reference}"><br/><span class="hint"><c:out value="${so.reference}"/></span></c:if></td>
                    <td class="amount">${so.amount}</td>
                    <td>${so.dayOfMonth}</td>
                    <td><c:if test="${so.status eq 'ACTIVE'}">${so.nextRunDate}</c:if></td>
                    <td>${so.endDate}</td>
                    <td>${so.lastRunDate}</td>
                    <td>${so.status}<c:if test="${so.failureCount gt 0}"><br/><span class="hint negative">${so.failureCount} failed</span></c:if></td>
                    <td>
                        <c:if test="${so.status eq 'ACTIVE' or so.status eq 'PAUSED'}">
                            <a href="${ctx}/standing-orders?edit=${so.id}">Change</a>
                            <form method="post" action="${ctx}/standing-orders/${so.id}/${so.status eq 'ACTIVE' ? 'pause' : 'resume'}" style="display:inline">
                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                <input type="submit" value="${so.status eq 'ACTIVE' ? 'Pause' : 'Resume'}"/>
                            </form>
                            <form method="post" action="${ctx}/standing-orders/${so.id}/cancel" style="display:inline"
                                  onsubmit="return confirm('Cancel this standing order?')">
                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                <input type="submit" value="Cancel"/>
                            </form>
                        </c:if>
                    </td>
                </tr>
            </c:forEach>
            <c:if test="${empty orders}"><tr><td colspan="10">No standing orders.</td></tr></c:if>
        </table>
        <p class="hint">Active standing orders total ${monthly} a month. A standing order stops after 3 failed payments.</p>
    </div>

    <div class="row">
        <c:if test="${not empty editing}">
            <div class="box col">
                <h3>Change standing order ${editing.id}</h3>
                <form method="post" action="${ctx}/standing-orders/${editing.id}/amend">
                    <table>
                        <tr><td>Amount</td><td><input name="amount" value="${editing.amount}" size="10"/></td></tr>
                        <tr><td>Day of month</td><td><input name="dayOfMonth" value="${editing.dayOfMonth}" size="3"/></td></tr>
                        <tr><td>End date</td><td><input type="date" name="endDate" value="${editing.endDate}"/></td></tr>
                    </table>
                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                    <input type="submit" value="Save"/> <a href="${ctx}/standing-orders">Cancel</a>
                </form>
            </div>
        </c:if>
        <div class="box col">
            <h3>New standing order</h3>
            <form method="post" action="${ctx}/standing-orders">
                <table>
                    <tr><td>From</td><td><select name="fromAccount">
                        <c:forEach items="${accounts}" var="a"><option value="${a.accountNumber}">${a.accountNumber} ${a.accountType}</option></c:forEach>
                    </select></td></tr>
                    <tr><td>To payee</td><td><select name="beneficiaryId">
                        <option value="">-- HPB account below --</option>
                        <c:forEach items="${payees}" var="p"><option value="${p.id}"><c:out value="${p.accountName}"/></option></c:forEach>
                    </select></td></tr>
                    <tr><td>or HPB account</td><td><input name="toAccount" size="12"/></td></tr>
                    <tr><td>Amount</td><td><input name="amount" size="10"/></td></tr>
                    <tr><td>Day of month</td><td><input name="dayOfMonth" size="3" value="1"/></td></tr>
                    <tr><td>Start</td><td><input type="date" name="startDate"/></td></tr>
                    <tr><td>End (optional)</td><td><input type="date" name="endDate"/></td></tr>
                    <tr><td>Reference</td><td><input name="reference" size="30" maxlength="140"/></td></tr>
                </table>
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                <input type="submit" value="Set up"/>
            </form>
        </div>
    </div>
</div>
</body>
</html>
