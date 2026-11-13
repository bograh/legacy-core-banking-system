<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - ${amlCase.caseRef}</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="base" value="${ctx}/admin/aml/cases/${amlCase.id}"/>
<div class="content">
    <h2>Case ${amlCase.caseRef} <span class="hint"><a href="${ctx}/admin/aml/cases">all cases</a></span></h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="row">
        <div class="box col">
            <table>
                <tr><td>Account</td><td><a href="${ctx}/teller/accounts/${amlCase.accountNumber}">${amlCase.accountNumber}</a> <c:out value="${amlCase.customerName}"/></td></tr>
                <tr><td>Status</td><td><b>${amlCase.status}</b></td></tr>
                <tr><td>Opened</td><td>${amlCase.openedAt.toLocalDate()} by ${amlCase.openedBy}</td></tr>
                <tr><td>Investigator</td><td>${amlCase.assignedTo}</td></tr>
                <c:if test="${not empty amlCase.sarReference}"><tr><td>SAR</td><td>${amlCase.sarReference}</td></tr></c:if>
                <c:if test="${not empty amlCase.outcome}"><tr><td>Outcome</td><td><c:out value="${amlCase.outcome}"/></td></tr></c:if>
            </table>
        </div>
        <c:if test="${amlCase.open}">
            <div class="box col">
                <form method="post" action="${base}/assign">Assign to <input name="text" size="12" value="${amlCase.assignedTo}"/>
                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/><input type="submit" value="Assign"/></form>
                <form method="post" action="${base}/note" style="margin-top:8px"><textarea name="text" rows="3" cols="40" placeholder="investigation note"></textarea><br/>
                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/><input type="submit" value="Add note"/></form>
            </div>
            <c:if test="${amlCase.status ne 'SAR_PENDING'}">
                <div class="box col">
                    <form method="post" action="${base}/close">No further action: <input name="text" size="28" placeholder="reason"/>
                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/><input type="submit" value="Close case"/></form>
                    <form method="post" action="${base}/sar" style="margin-top:8px">Grounds for suspicion<br/><textarea name="text" rows="3" cols="40"></textarea><br/>
                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/><input type="submit" value="Request SAR"/></form>
                    <p class="hint">The MLRO approves SARs in the approval queue. Do not tell the customer (tipping off).</p>
                </div>
            </c:if>
        </c:if>
    </div>
    <div class="box">
        <h3>Alerts</h3>
        <table class="grid">
            <tr><th>#</th><th>Raised</th><th>Rule</th><th class="amount">Amount</th><th>Details</th></tr>
            <c:forEach items="${alerts}" var="a">
                <tr><td>${a.id}</td><td>${a.createdAt.toLocalDate()}</td><td>${a.rule}</td><td class="amount">${a.amount}</td><td><c:out value="${a.details}"/></td></tr>
            </c:forEach>
        </table>
    </div>
    <div class="box">
        <h3>Notes</h3>
        <table class="grid">
            <c:forEach items="${notes}" var="n">
                <tr><td style="width:160px">${n.createdAt.toLocalDate()} ${n.createdAt.toLocalTime().withNano(0)}<br/>${n.author}</td><td><c:out value="${n.note}"/></td></tr>
            </c:forEach>
        </table>
    </div>
</div>
</body>
</html>
