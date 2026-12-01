<%--
    타이틀 화면 (첫 진입 페이지)
    "시작하기" → /main (MainC) → 캐릭터 생성 화면(UserInfo/userInfo.jsp)
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<% String ctx = request.getContextPath(); %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Living Sapporo - 삿포로에서 1년 살아보기</title>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css">
</head>
<body class="season-summer">
<div class="container">
    <div class="banner" style="background-image: url('<%= ctx %>/images/title.jpg'); height: 300px;"></div>

    <div class="content title-screen">
        <h1>Living Sapporo</h1>
        <p class="subtitle">
            워킹홀리데이로 떠나는 삿포로 1년 살이<br>
            2025.06.23 ~ 2026.06.23
        </p>
        <a class="btn" href="<%= ctx %>/main">시작하기</a>
    </div>
</div>
</body>
</html>
