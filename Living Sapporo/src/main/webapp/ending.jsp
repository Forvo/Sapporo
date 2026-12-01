<%--
    엔딩 화면 (GameC 의 GET /game 에서 forward 됨)

    [GameC 가 넘겨주는 request 속성]
     - player      : Player  (최종 스탯)
     - endingTitle : String  (엔딩 제목)  ← GameC.decideEnding() 에서 결정
     - endingDesc  : String  (엔딩 설명)
     - lastResult  : String  (마지막 선택 결과, 없을 수 있음)

    [테마] 정상 귀국(6월) = 여름 테마 / 조기 귀국(게임오버) = 겨울 테마
--%>
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.sb.stimulation.Player" %>
<%
    Player player = (Player) request.getAttribute("player");
    String lastResult = (String) request.getAttribute("lastResult");
    String ctx = request.getContextPath();
    boolean gameOver = player.isGameOver();
    String season = gameOver ? "winter" : "summer";
%>
<html>
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Living Sapporo - 엔딩</title>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css">
</head>
<body class="season-<%= season %>">
<div class="container">

    <div class="banner" style="background-image: url('<%= ctx %>/images/<%= gameOver ? "winter" : "title" %>.jpg')">
        <span class="banner-label"><%= player.isVisaFailed() ? "비자 심사 탈락" : (player.isDeported() ? "3주 뒤 강제 귀국" : (gameOver ? "예정보다 이른 귀국" : "2026년 6월 23일")) %></span>
    </div>

    <div class="content ending">

        <% if (lastResult != null) { %>
        <div class="result">📝 <%= lastResult %></div>
        <% } %>

        <%-- 정상 귀국 시: 2026년 6월 실제 뉴스(이른 무더위, YOSAKOI 소란 축제)를 배경으로 사용 --%>
        <p class="ending-date">
            <%= player.isVisaFailed()
                    ? "비행기 표도 끊지 못한 채 워킹홀리데이 도전이 멈추고 말았다…"
                    : (player.isDeported()
                        ? "입국 3주 뒤, 전입신고 미이행으로 강제 귀국 조치되었다…"
                        : (gameOver
                            ? "짐을 싸서 신치토세 공항으로 향한다…"
                            : "6월 초부터 30℃를 넘는 이른 더위, 오도리 공원에는 YOSAKOI 소란 축제의 열기가 남아 있다. 오늘은 귀국하는 날.")) %>
        </p>

        <div class="ending-title">🏁 ${endingTitle}</div>
        <p>${endingDesc}</p>

        <%-- ===== 최종 스탯 ===== --%>
        <table>
            <tr><td>이름</td><td><%= player.getName() %> (<%= player.getAge() %>세)</td></tr>
            <tr><td>남은 자금</td><td>¥<%= String.format("%,d", player.getMoney()) %></td></tr>
            <tr><td>일본어</td><td><%= player.getJp() %> (시작: <%= player.getJpLevel() %>)</td></tr>
            <tr><td>체력</td><td><%= player.getHealth() %></td></tr>
            <tr><td>멘탈</td><td><%= player.getMental() %></td></tr>
            <tr><td>삿포로 생활</td><td><%= (player.getTurn() / 2) %> 개월<%= (player.getTurn() % 2 == 1) ? " 2주" : "" %> (<%= player.getTurn() %>턴)</td></tr>
        </table>

        <a class="btn" href="<%= ctx %>/game?action=restart">처음부터 다시하기</a>
    </div>
</div>
</body>
</html>
