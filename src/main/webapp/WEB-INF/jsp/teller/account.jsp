<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Account ${account.accountNumber}</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="base" value="${ctx}/teller/accounts/${account.accountNumber}"/>
<div class="content">
    <h2>Account ${account.accountNumber} <span class="hint">${account.accountType} &middot; ${account.status}</span></h2>
    <%@ include file="../common/messages.jspf" %>

    <div class="box">
        <table>
            <tr><td>Holder</td><td><c:out value="${account.ownerName}"/> (${account.customerNumber})</td></tr>
            <tr><td>Status</td><td><b>${account.status}</b></td></tr>
            <tr><td>Balance</td><td class="amount ${account.balance lt 0 ? 'negative' : ''}">${account.formattedBalance}</td></tr>
            <tr><td>Held</td><td class="amount">${account.heldAmount}</td></tr>
            <tr><td>Available</td><td class="amount">${account.availableBalance}</td></tr>
            <tr><td>Overdraft limit</td><td class="amount">${account.overdraftLimit}</td></tr>
            <tr><td>Opened</td><td>${account.openedDate}</td></tr>
        </table>
        <p><a href="${ctx}/accounts/${account.accountNumber}">Transactions and statements</a></p>
    </div>

    <div class="row">
        <c:if test="${account.status ne 'CLOSED'}">
            <div class="box col">
                <h3>Status</h3>
                <c:if test="${account.status eq 'ACTIVE'}">
                    <form method="post" action="${base}/freeze">
                        Reason <input name="reason" size="28" required/>
                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                        <input type="submit" value="Freeze now"/>
                    </form>
                    <p class="hint">Takes effect immediately. Unfreezing needs a second approver.</p>
                </c:if>
                <c:if test="${account.status eq 'DORMANT'}">
                    <form method="post" action="${base}/reactivate">
                        ID seen <input name="idChecked" size="24" placeholder="e.g. passport P1234567" required/>
                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                        <input type="submit" value="Request reactivation"/>
                    </form>
                    <p class="hint">Dormant: no customer activity for 12 months. The customer must show ID; a second officer approves.</p>
                </c:if>
                <c:if test="${account.status eq 'FROZEN'}">
                    <form method="post" action="${base}/unfreeze">
                        Reason <input name="reason" size="28" required/>
                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                        <input type="submit" value="Request unfreeze"/>
                    </form>
                </c:if>
                <form method="post" action="${base}/close" style="margin-top:10px">
                    Reason <input name="reason" size="28" required/>
                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                    <input type="submit" value="Request closure"/>
                </form>
                <p class="hint">The balance must be zero and legal or manual holds released first.</p>
            </div>
        </c:if>
        <c:if test="${account.accountType eq 'CURRENT' and account.status ne 'CLOSED'}">
            <div class="box col">
                <h3>Overdraft</h3>
                <form method="post" action="${base}/overdraft">
                    New limit <input name="limit" size="10" required/>
                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                    <input type="submit" value="Request change"/>
                </form>
                <p class="hint">Current limit ${account.overdraftLimit}. Needs a second approver.</p>
            </div>
        </c:if>
        <c:if test="${account.status ne 'CLOSED'}">
            <div class="box col">
                <h3>Place a hold</h3>
                <form method="post" action="${base}/holds">
                    <table>
                        <tr><td>Amount</td><td><input name="amount" size="10" required/></td></tr>
                        <tr><td>Type</td><td><select name="holdType">
                            <option value="MANUAL">Manual (branch)</option>
                            <option value="LEGAL">Legal (court order)</option>
                        </select></td></tr>
                        <tr><td>Reason</td><td><input name="reason" size="28" required/></td></tr>
                        <tr><td>Expires</td><td><input name="expiryDate" size="10" placeholder="yyyy-mm-dd"/></td></tr>
                    </table>
                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                    <input type="submit" value="Place hold"/>
                </form>
            </div>
        </c:if>
    </div>

    <c:if test="${not empty pending}">
        <div class="box">
            <h3>Awaiting approval</h3>
            <table class="grid">
                <tr><th>#</th><th>Submitted</th><th>Type</th><th>Summary</th><th>Maker</th></tr>
                <c:forEach items="${pending}" var="r">
                    <tr><td>${r.id}</td><td><fmt:formatDate value="${r.createdAt}" pattern="dd/MM/yyyy HH:mm"/></td>
                        <td>${r.requestType}</td><td><c:out value="${r.summary}"/></td><td>${r.makerUsername}</td></tr>
                </c:forEach>
            </table>
            <p><a href="${ctx}/teller/approvals">Approval queue</a></p>
        </div>
    </c:if>

    <c:if test="${not empty feeArrears}">
        <div class="box">
            <h3>Unpaid fees</h3>
            <table class="grid">
                <tr><th>Raised</th><th>Fee</th><th class="amount">Amount</th><th class="amount">Collected</th><th>Status</th><th></th></tr>
                <c:forEach items="${feeArrears}" var="f">
                    <tr><td><fmt:formatDate value="${f.createdAt}" pattern="dd/MM/yyyy"/></td><td><c:out value="${f.description}"/></td>
                        <td class="amount">${f.amount}</td><td class="amount">${f.collected}</td>
                        <td>${f.status}<c:if test="${not empty f.waivedBy}"> by ${f.waivedBy}</c:if></td>
                        <td><c:if test="${f.status eq 'OUTSTANDING'}">
                            <form method="post" action="${base}/arrears/${f.id}/waive" style="display:inline">
                                <input name="reason" size="16" placeholder="reason" required/>
                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                <input type="submit" value="Waive"/>
                            </form></c:if></td></tr>
                </c:forEach>
            </table>
            <p class="hint">Unpaid fees are collected automatically from money coming into the account.</p>
        </div>
    </c:if>

    <div class="box">
        <h3>Holds</h3>
        <table class="grid">
            <tr><th>#</th><th>Type</th><th class="amount">Amount</th><th>Reason</th><th>Placed</th><th>Expires</th>
                <th>Status</th><th></th></tr>
            <c:forEach items="${holds}" var="h">
                <tr>
                    <td>${h.id}</td>
                    <td>${h.holdType}</td>
                    <td class="amount">${h.amount}</td>
                    <td><c:out value="${h.reason}"/></td>
                    <td><fmt:formatDate value="${h.placedAt}" pattern="dd/MM/yyyy"/> ${h.placedBy}</td>
                    <td><fmt:formatDate value="${h.expiryDate}" pattern="dd/MM/yyyy"/></td>
                    <td>${h.status}</td>
                    <td>
                        <c:if test="${h.status eq 'ACTIVE' and h.holdType ne 'CARD'}">
                            <form method="post" action="${base}/holds/${h.id}/release" style="display:inline">
                                <c:if test="${h.holdType eq 'LEGAL'}"><input name="reason" size="14" placeholder="reason" required/></c:if>
                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                <input type="submit" value="${h.holdType eq 'LEGAL' ? 'Request release' : 'Release'}"/>
                            </form>
                        </c:if>
                    </td>
                </tr>
            </c:forEach>
            <c:if test="${empty holds}"><tr><td colspan="8">No holds.</td></tr></c:if>
        </table>
    </div>

    <div class="box">
        <h3>Cards</h3>
        <table class="grid">
            <tr><th>Card</th><th>Name on card</th><th>Expiry</th><th class="amount">Daily limit</th><th>Status</th><th></th></tr>
            <c:forEach items="${cards}" var="card">
                <c:set var="cardBase" value="${base}/cards/${card.cardNumber}"/>
                <tr><td>${card.maskedNumber}</td><td><c:out value="${card.cardholderName}"/></td><td>${card.expiry}</td>
                    <td class="amount">${card.dailyLimit}</td>
                    <td>${card.status}<c:if test="${not empty card.blockReason}"> <span class="hint"><c:out value="${card.blockReason}"/></span></c:if></td>
                    <td>
                        <c:if test="${card.status ne 'BLOCKED'}">
                            <form method="post" action="${cardBase}/block" style="display:inline">
                                <input name="reason" size="10" placeholder="reason"/>
                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                <input type="submit" value="Block"/>
                            </form>
                        </c:if>
                        <c:if test="${card.status eq 'BLOCKED' and account.status ne 'CLOSED'}">
                            <form method="post" action="${cardBase}/unblock" style="display:inline">
                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                <input type="submit" value="Unblock"/>
                            </form>
                        </c:if>
                        <c:if test="${card.status ne 'BLOCKED'}">
                            <form method="post" action="${cardBase}/limit" style="display:inline">
                                <input name="dailyLimit" size="7" placeholder="limit" required/>
                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                <input type="submit" value="Set limit"/>
                            </form>
                        </c:if>
                    </td></tr>
            </c:forEach>
            <c:if test="${empty cards}"><tr><td colspan="6">No cards.</td></tr></c:if>
        </table>
        <c:if test="${account.status eq 'ACTIVE'}">
            <form method="post" action="${base}/cards" style="margin-top:10px">
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                <input type="submit" value="Issue debit card"/>
            </form>
            <p class="hint">Limit increases need a second approver; decreases apply at once.</p>
        </c:if>
    </div>

    <div class="box">
        <h3>Recent transactions</h3>
        <table class="grid">
            <tr><th>Date</th><th>Reference</th><th>Type</th><th>Description</th><th class="amount">Amount</th>
                <th class="amount">Balance</th></tr>
            <c:forEach items="${transactions}" var="t">
                <tr><td><fmt:formatDate value="${t.date}" pattern="dd/MM/yyyy HH:mm"/></td><td>${t.reference}</td>
                    <td>${t.type}</td><td><c:out value="${t.description}"/></td>
                    <td class="amount">${t.amount}</td><td class="amount">${t.balanceAfter}</td></tr>
            </c:forEach>
            <c:if test="${empty transactions}"><tr><td colspan="6">No transactions.</td></tr></c:if>
        </table>
    </div>
</div>
</body>
</html>
