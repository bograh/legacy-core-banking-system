<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Online Banking - Messages</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="content">
    <h2>Messages</h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="row">
        <div class="box col" style="flex:2">
            <table class="grid">
                <tr><th>When</th><th>Message</th><th>Sent by</th></tr>
                <c:forEach items="${messages}" var="m">
                    <tr><td>${m.createdAt.toLocalDate()} ${m.createdAt.toLocalTime().withNano(0)}</td>
                        <td><b><c:out value="${m.subject}"/></b><br/><c:out value="${m.body}"/></td>
                        <td>${m.channels.replace('INBOX+', '').replace('INBOX', 'inbox only').replace('+', ', ').toLowerCase()}</td></tr>
                </c:forEach>
                <c:if test="${empty messages}"><tr><td colspan="3">No messages.</td></tr></c:if>
            </table>
        </div>
        <div class="box col">
            <h3>Alert settings</h3>
            <form method="post" action="${ctx}/messages/settings">
                <p><label><input type="checkbox" name="emailEnabled" value="true" ${prefs.emailEnabled ? 'checked' : ''}/> Email to <c:out value="${customer.email}"/></label><br/>
                    <label><input type="checkbox" name="smsEnabled" value="true" ${prefs.smsEnabled ? 'checked' : ''}/> Text message to <c:out value="${customer.phone}"/></label></p>
                <table>
                    <tr><td>Payments out of</td><td><input name="largeDebitThreshold" size="8" value="${prefs.largeDebitThreshold}"/> or more</td></tr>
                    <tr><td>Balance falls below</td><td><input name="lowBalanceThreshold" size="8" value="${prefs.lowBalanceThreshold}"/></td></tr>
                </table>
                <p><label><input type="checkbox" name="cardDeclines" value="true" ${prefs.cardDeclines ? 'checked' : ''}/> Declined card payments</label><br/>
                    <label><input type="checkbox" name="requestOutcomes" value="true" ${prefs.requestOutcomes ? 'checked' : ''}/> Decisions on my requests (payments, loans, deposits)</label></p>
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                <input type="submit" value="Save"/>
            </form>
            <p class="hint">Alerts always appear here. To change your email or phone number, visit a branch.</p>
        </div>
    </div>
</div>
</body>
</html>
