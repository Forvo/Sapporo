<%--
    월별 진행 화면 (GameC 의 GET /game 에서 forward 됨)

    [GameC 가 넘겨주는 request 속성]
     - player     : Player      (현재 스탯)
     - event      : MonthEvent  (이번 달 이벤트)
     - lastResult : String      (직전 선택 결과, 첫 턴에는 null)
     - totalTurns : Integer     (전체 턴 수)
     - livingCost : Integer     (월 생활비)

    [화면 구성]
     .banner    : 계절 배너 이미지 (images/{season}.jpg)
     .status    : 날짜 / 돈 / 게이지
     .result    : 직전 선택 결과
     .news      : 이달의 홋카이도 뉴스 (실제 사건 기반)
     .situation : 상황 설명
     .question  : 질문
     .answer    : 선택지 버튼 (POST /game, choice=번호)

    [계절 테마]
     body 에 class="season-{season}" 를 붙이면 css/style.css 의 계절 색상/효과가 적용된다.

    ※ JSTL 의존성이 없어서 반복/조건은 스크립틀릿으로 처리했다.
       pom.xml 에 JSTL 을 추가하면 <c:forEach> 로 바꿀 수 있다.
--%>
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.sb.stimulation.Player" %>
<%@ page import="com.sb.stimulation.MonthEvent" %>
<%@ page import="java.util.List" %>
<%!
    /** 게이지 HTML 생성 (30 이하이면 빨간색 danger 클래스) */
    private String gauge(String label, int value) {
        String cls = value <= 30 ? "gauge danger" : "gauge";
        return "<div class=\"gauge-item\">" + label + " <b>" + value + "</b>"
                + "<div class=\"" + cls + "\"><span style=\"width:" + value + "%\"></span></div></div>";
    }
%>
<%
    Player player = (Player) request.getAttribute("player");
    MonthEvent event = (MonthEvent) request.getAttribute("event");
    String lastResult = (String) request.getAttribute("lastResult");
    int totalTurns = (Integer) request.getAttribute("totalTurns");
    int livingCost = (Integer) request.getAttribute("livingCost");
    int baseLivingCost = (Integer) request.getAttribute("baseLivingCost");
    boolean isShiftStep = Boolean.TRUE.equals(request.getAttribute("isShiftStep"));
    String ctx = request.getContextPath();
    String season = event.getSeason();
%>
<html>
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Living Sapporo - <%= event.getDateLabel() %></title>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css">
</head>
<body class="season-<%= season %>">
<div class="container">

    <%-- ===== 계절 배너 ===== --%>
    <div class="banner" style="background-image: url('<%= ctx %>/images/<%= season %>.jpg')">
        <span class="banner-label"><%= event.getDateLabel() %></span>
    </div>

    <div class="content">

        <%-- ===== 상태 바 ===== --%>
        <div class="status">
            <div class="date-row">
                <span class="date">👤 <%= player.getName() %> (<%= player.getAge() %>세 · 난이도 <%= player.getDifficultyLabel() %>)</span>
                <span class="turn"><%= player.getTurn() + 1 %> / <%= totalTurns %> 턴 (<%= (player.getTurn() / 2) + 1 %>개월차)</span>
            </div>
            <div class="info-row">
                <span>💴 <b>¥<%= String.format("%,d", player.getMoney()) %></b></span>
                <% if (player.isHasJob()) { %>
                <span>💼 시급 ¥<%= String.format("%,d", player.getHourlyWage()) %> · 주 <%= player.getShiftDays() %>회 (월 ¥<%= String.format("%,d", player.getMonthlyIncome()) %>)</span>
                <% } else { %>
                <span>💼 알바 없음 (월 ¥0)</span>
                <% } %>
                <span>🏠 월 지출 ¥<%= String.format("%,d", livingCost) %> (야칭 ¥<%= String.format("%,d", player.getMonthlyRent()) %> + 관리비 ¥<%= String.format("%,d", player.getTotalMgmtFee()) %><%= player.isWinterGasSeason() ? "❄겨울가스2배" : "" %> + 생활비 ¥<%= String.format("%,d", baseLivingCost) %>)</span>
            </div>
            <div class="gauges">
                <%= gauge("🗣 일본어", player.getJp()) %>
                <%= gauge("💪 체력", player.getHealth()) %>
                <%= gauge("🙂 멘탈", player.getMental()) %>
            </div>
        </div>

        <%-- ===== 직전 선택 결과 (첫 턴에는 표시 안 함) ===== --%>
        <% if (lastResult != null) { %>
        <div class="result">📝 <%= lastResult %></div>
        <% } %>

        <%-- ===== 이달의 홋카이도 뉴스 (news 가 없으면 표시 안 함) ===== --%>
        <% if (event.getNews() != null) { %>
        <div class="news">
            <span class="news-label">📰 이달의 홋카이도 뉴스</span><br>
            <%= event.getNews() %>
        </div>
        <% } %>

        <%-- ===== 이벤트 ===== --%>
        <h2 class="event-title"><%= event.getTitle() %></h2>

        <div class="situation">
            <%= event.getSituation() %>
        </div>

        <div class="question">
            <%= event.getQuestion() %>
        </div>

        <%-- ===== 선택지: 시프트 제출 단계면 shiftDays(2~5), 일반 이벤트면 choice(0부터) 전달 ===== --%>
        <div class="answer">
            <form action="<%= ctx %>/game" method="post">
                <%
                    List<MonthEvent.Choice> choices = event.getChoices();
                    for (int i = 0; i < choices.size(); i++) {
                        if (isShiftStep) {
                %>
                <button type="submit" name="shiftDays" value="<%= i + 2 %>"><%= choices.get(i).getText() %></button>
                <%
                        } else {
                %>
                <button type="submit" name="choice" value="<%= i %>"><%= choices.get(i).getText() %></button>
                <%
                        }
                    }
                %>
            </form>
        </div>

        <div class="footer">
            <a href="<%= ctx %>/game?action=restart">처음부터 다시하기</a>
        </div>
    </div>
</div>
</body>
</html>
