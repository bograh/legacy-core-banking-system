<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
    <title>HPB Core Banking - Customers</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cbs.css"/>
</head>
<body>
<%@ include file="../common/header.jspf" %>
<div class="content">
    <h2>Customer search</h2>
    <%@ include file="../common/messages.jspf" %>
    <div class="box">
        <form method="get" action="${pageContext.request.contextPath}/teller/customers">
            Name, email or customer no. <input name="q" value="<c:out value='${q}'/>" size="30"/>
            <input type="submit" value="Search"/>
            &nbsp; <a href="${pageContext.request.contextPath}/teller/customers/new">Onboard new customer</a>
        </form>
    </div>
    <c:if test="${not empty q}">
        <div class="box">
            <table class="grid">
                <tr><th>Customer no.</th><th>Name</th><th>Email</th><th>Phone</th><th>Login</th><th>KYC</th></tr>
                <c:forEach items="${customers}" var="c">
                    <tr>
                        <td><a href="${pageContext.request.contextPath}/teller/customers/${c.id}">${c.customerNumber}</a></td>
                        <td>${c.fullName}</td>
                        <td><c:out value="${c.email}"/></td>
                        <td><c:out value="${c.phone}"/></td>
                        <td><c:out value="${c.username}"/></td>
                        <td>${c.kycStatus}</td>
                    </tr>
                </c:forEach>
                <c:if test="${empty customers}"><tr><td colspan="6">No matching customers.</td></tr></c:if>
            </table>
        </div>
    </c:if>
</div>
</body>
</html>
