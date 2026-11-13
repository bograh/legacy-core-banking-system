<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Staff users</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="content">
    <h2>Staff users</h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="box">
        <table class="grid">
            <tr><th>Username</th><th>Name</th><th>Role</th><th class="amount">Approval limit</th><th>Status</th><th>Last login</th><th></th></tr>
            <c:forEach items="${users}" var="u">
                <tr><td>${u.username}</td><td><c:out value="${u.fullName}"/></td><td>${u.role}</td>
                    <td class="amount"><c:choose><c:when test="${not empty u.approvalLimit}">${u.approvalLimit}</c:when>
                        <c:otherwise><span class="hint">role default</span></c:otherwise></c:choose></td>
                    <td>${u.status}<c:if test="${u.failedLogins gt 0}"> <span class="hint">(${u.failedLogins} failed)</span></c:if>
                        <c:if test="${u.mustChangePassword}"><br/><span class="hint">temporary password</span></c:if></td>
                    <td>${u.lastLoginAt}</td>
                    <td><a href="${ctx}/admin/staff?edit=${u.id}">Edit</a>
                        <form method="post" action="${ctx}/admin/staff/${u.id}/status" style="display:inline">
                            <input type="hidden" name="status" value="${u.status eq 'ACTIVE' ? 'DISABLED' : 'ACTIVE'}"/>
                            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                            <input type="submit" value="${u.status eq 'ACTIVE' ? 'Disable' : (u.status eq 'LOCKED' ? 'Unlock' : 'Enable')}"/>
                        </form>
                        <form method="post" action="${ctx}/admin/staff/${u.id}/reset-password" style="display:inline">
                            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                            <input type="submit" value="Reset password"/>
                        </form></td></tr>
            </c:forEach>
            <c:if test="${empty users}"><tr><td colspan="7">No staff users yet.</td></tr></c:if>
        </table>
        <p class="hint">Role defaults: teller ${roleLimits.TELLER}, supervisor ${roleLimits.SUPERVISOR}, admin no limit.
            Users configured on the server (admin, teller1, teller2) are not listed and get their role default. Accounts lock after 5 wrong passwords.</p>
    </div>
    <div class="row">
        <c:if test="${not empty editing}">
            <div class="box col">
                <h3>Edit ${editing.username}</h3>
                <form method="post" action="${ctx}/admin/staff/${editing.id}">
                    <table>
                        <tr><td>Name</td><td><input name="fullName" size="28" value="<c:out value='${editing.fullName}'/>"/></td></tr>
                        <tr><td>Role</td><td><select name="role"><c:forEach items="${['TELLER','SUPERVISOR','ADMIN']}" var="r"><option ${r eq editing.role ? 'selected' : ''}>${r}</option></c:forEach></select></td></tr>
                        <tr><td>Approval limit</td><td><input name="approvalLimit" size="12" value="${editing.approvalLimit}" placeholder="role default"/></td></tr>
                    </table>
                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                    <input type="submit" value="Save"/> <a href="${ctx}/admin/staff">Cancel</a>
                </form>
            </div>
        </c:if>
        <div class="box col">
            <h3>New staff user</h3>
            <form method="post" action="${ctx}/admin/staff">
                <table>
                    <tr><td>Username</td><td><input name="username" size="16"/></td></tr>
                    <tr><td>Name</td><td><input name="fullName" size="28"/></td></tr>
                    <tr><td>Role</td><td><select name="role"><option>TELLER</option><option>SUPERVISOR</option><option>ADMIN</option></select></td></tr>
                    <tr><td>Approval limit</td><td><input name="approvalLimit" size="12" placeholder="role default"/></td></tr>
                </table>
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                <input type="submit" value="Create"/>
            </form>
        </div>
    </div>
</div>
</body>
</html>
