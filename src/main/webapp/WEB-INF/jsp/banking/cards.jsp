<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Online Banking - Cards</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="content">
    <h2>Your cards</h2>
    <%@ include file="../common/messages.jspf" %>
    <c:forEach items="${cards}" var="card" varStatus="st">
        <c:set var="base" value="${ctx}/cards/${st.index}"/>
        <div class="box">
            <h3>${card.maskedNumber} <span class="hint">account ${card.account.accountNumber}, expires ${card.expiry}</span></h3>
            <p>Status: <b>${card.status}</b><c:if test="${not empty card.blockReason}"> (<c:out value="${card.blockReason}"/>)</c:if>
                &nbsp; Daily limit ${card.dailyLimit}
                &nbsp; Online purchases: <b>${card.onlineEnabled ? 'on' : 'off'}</b>
                <c:if test="${not empty card.travelTo and not card.travelTo.isBefore(today)}">&nbsp; Travelling ${card.travelFrom} to ${card.travelTo}</c:if></p>
            <c:if test="${card.status ne 'LOST'}">
                <div class="row">
                    <div class="col">
                        <c:if test="${card.status eq 'INACTIVE'}">
                            <form method="post" action="${base}/activate" style="display:inline">
                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                <input type="submit" value="Activate card"/>
                            </form>
                        </c:if>
                        <c:if test="${card.status eq 'ACTIVE'}">
                            <form method="post" action="${base}/freeze" style="display:inline">
                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                <input type="submit" value="Freeze card"/>
                            </form>
                        </c:if>
                        <c:if test="${card.frozenByCardholder}">
                            <form method="post" action="${base}/unfreeze" style="display:inline">
                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                <input type="submit" value="Unfreeze card"/>
                            </form>
                        </c:if>
                        <form method="post" action="${base}/${card.onlineEnabled ? 'online-off' : 'online-on'}" style="display:inline">
                            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                            <input type="submit" value="${card.onlineEnabled ? 'Switch off' : 'Switch on'} online purchases"/>
                        </form>
                        <p class="hint">Freezing stops new purchases and withdrawals until you unfreeze. Standing orders and payments are not affected.</p>
                    </div>
                    <div class="col">
                        <form method="post" action="${base}/travel">
                            Travelling? <input type="date" name="from" value="${card.travelFrom}"/> to <input type="date" name="to" value="${card.travelTo}"/><br/>
                            Where <input name="note" size="24" maxlength="100" value="<c:out value='${card.travelNote}'/>"/>
                            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                            <input type="submit" value="Save"/>
                        </form>
                    </div>
                    <div class="col">
                        <form method="post" action="${base}/lost" onsubmit="return confirm('This stops the card for good and sends you a new one. Continue?')">
                            Lost or stolen? <input name="circumstances" size="24" maxlength="100" placeholder="where / when (optional)"/>
                            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                            <input type="submit" value="Report lost or stolen"/>
                        </form>
                    </div>
                </div>
            </c:if>
            <c:if test="${card.status eq 'LOST'}"><p class="hint">Replaced by **** ${card.replacedBy.substring(12)}.</p></c:if>
        </div>
    </c:forEach>
    <c:if test="${empty cards}"><div class="box">You have no cards.</div></c:if>
</div>
</body>
</html>
