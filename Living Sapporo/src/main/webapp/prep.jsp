<%--
    출국 전 준비 화면 (GameC 의 GET /game 에서 phase 가 PLAY 가 아닐 때 forward 됨)

    [Player.phase 에 따라 3단계로 나뉨]
     1) VISA    : 워킹홀리데이 비자 신청 (2024~2025 합격률 적용, 불합격 시 즉시 게임오버)
     2) HOUSING : 출국 전 집 구하기 (일본 부동산 vs 한인 부동산)
                  - 일본 부동산 선택 시 워홀 비자 처리 불가 안내 후 다시 이 화면으로 복귀
     3) BROKERS : 한인 부동산 가명 업체 3곳 중 선택 (1곳은 악덕 부동산 조건)

    [GameC 가 넘겨주는 request 속성]
     - player     : Player
     - lastResult : String (직전 안내/결과 문구, 없을 수 있음)
--%>
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.sb.stimulation.Player" %>
<%
    Player player = (Player) request.getAttribute("player");
    String lastResult = (String) request.getAttribute("lastResult");
    String ctx = request.getContextPath();
    String phase = player.getPhase();
%>
<html>
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Living Sapporo - 출국 전 준비</title>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css">
</head>
<body class="season-summer">
<div class="container">

    <div class="banner" style="background-image: url('<%= ctx %>/images/title.jpg')">
        <span class="banner-label">
            <% if (Player.PHASE_VISA.equals(phase)) { %>
                출국 준비 1단계 · 비자 신청
            <% } else if (Player.PHASE_HOUSING.equals(phase)) { %>
                출국 준비 2단계 · 집 구하기
            <% } else { %>
                출국 준비 2단계 · 한인 부동산 선택
            <% } %>
        </span>
    </div>

    <div class="content">

        <%-- ===== 현재 플레이어 요약 ===== --%>
        <div class="status">
            <div class="date-row">
                <span class="date">👤 <%= player.getName() %> (<%= player.getAge() %>세)</span>
                <span class="turn">출국 예정일: 2025년 6월 23일</span>
            </div>
            <div class="info-row">
                <span>💴 보유 자금 <b>¥<%= String.format("%,d", player.getMoney()) %></b></span>
                <span>🗣 일본어 <b><%= player.getJp() %></b> (<%= player.getJpLevel() %>)</span>
                <span>💪 체력 <b><%= player.getHealth() %></b></span>
                <span>🙂 멘탈 <b><%= player.getMental() %></b></span>
            </div>
        </div>

        <%-- ===== 직전 결과 / 안내 메시지 ===== --%>
        <% if (lastResult != null) { %>
        <div class="result">📝 <%= lastResult %></div>
        <% } %>

        <%-- =================================================================
             1단계: 워킹홀리데이 비자 신청
             ================================================================= --%>
        <% if (Player.PHASE_VISA.equals(phase)) { %>

        <div class="news">
            <span class="news-label">📰 일본 워킹홀리데이 비자 소식</span><br>
            일본 워킹홀리데이 지원자가 크게 늘어나면서 신청 시기에 따라 경쟁이 치열해지고 있다.
        </div>

        <h2 class="event-title">워킹홀리데이 비자 신청</h2>
        <div class="situation">
            삿포로로 떠나려면 먼저 워킹홀리데이 비자 심사에 합격해야 한다.
            이유서와 계획서를 꼼꼼히 작성했다. <strong>불합격하면 이번 출국은 그대로 무산된다!</strong>
        </div>
        <div class="question">어느 분기에 비자를 신청할까?</div>

        <div class="answer">
            <form action="<%= ctx %>/game" method="post">
                <button type="submit" name="visaQuarter" value="2024Q4">
                    2024년 4분기 신청 — 미리 여유 있게 준비해서 지원
                </button>
                <button type="submit" name="visaQuarter" value="2025Q1">
                    2025년 1분기 신청 — 출국 3~5개월 전 지원
                </button>
                <button type="submit" name="visaQuarter" value="2025Q2">
                    2025년 2분기 신청 — 6월 출국 직전 막차 도전
                </button>
            </form>
        </div>

        <%-- =================================================================
             2단계: 부동산 유형 선택 (일본 현지 부동산 vs 한인 부동산)
             ================================================================= --%>
        <% } else if (Player.PHASE_HOUSING.equals(phase)) { %>

        <h2 class="event-title">출국 전 삿포로 집 구하기</h2>
        <div class="situation">
            무사히 비자를 손에 넣었다! 이제 출국 전에 삿포로에서 지낼 집을 미리 구해 두어야 한다.
            현지 도착 후 집을 구하는 건 너무 리스크가 크니 한국에서 미리 계약을 진행하자.
        </div>
        <div class="question">어떤 부동산을 통해 집을 알아볼까?</div>

        <div class="answer">
            <form action="<%= ctx %>/game" method="post">
                <button type="submit" name="agencyType" value="japan">
                    일본 현지 부동산에 직접 문의한다 (수수료가 덜 들 것 같다)
                </button>
                <button type="submit" name="agencyType" value="korean">
                    한인 부동산을 통해 알아본다 (한국어로 편하게 계약할 수 있다)
                </button>
            </form>
        </div>

        <%-- =================================================================
             2-1단계: 한인 부동산 가명 업체 3곳 중 선택
             ================================================================= --%>
        <% } else if (Player.PHASE_BROKERS.equals(phase)) { %>

        <div class="news">
            <span class="news-label">📰 2025년 삿포로역 인근 1K 시세 & 프로판가스</span><br>
            삿포로역 주변 1K 평균 야칭은 약 ¥51,000~¥56,000(신축·역세권 ¥60,000대), 공익비는 약 ¥3,000~¥6,000 수준이다.
            삿포로는 대부분 프로판가스(LP가스)를 사용해 관리비에 가스비가 포함되며, 겨울철(11~3월)에는 프로판가스 비용이 2배로 뛴다.
        </div>

        <h2 class="event-title">한인 부동산 업체 선택</h2>
        <div class="situation">
            삿포로역 인근 1K 매물을 다루는 한인 부동산 3곳에서 견적과 조건을 보내왔다.
            조건을 잘 살펴보고 계약을 진행할 업체를 고르자.
        </div>
        <div class="question">어느 업체와 계약할까?</div>

        <div class="answer">
            <form action="<%= ctx %>/game" method="post">
                <button type="submit" name="broker" value="hokkaido">
                    <strong>① 북해도 하우스</strong><br>
                    삿포로역 인근 표준 1K · 정찰제 중개 | 초기비용 ¥120,000 · 야칭 ¥52,000 · 관리비 ¥11,000(프로판가스 포함)
                </button>
                <button type="submit" name="broker" value="sapporo">
                    <strong>② 삿포로 홈즈</strong><br>
                    삿포로역 도보 5분 신축·오토록 1K · 한국어 계약서 | 초기비용 ¥200,000 · 야칭 ¥64,000 · 관리비 ¥13,000(프로판가스 포함)
                </button>
                <button type="submit" name="broker" value="snowdream">
                    <strong>③ 스노우 드림 부동산</strong><br>
                    🔥오늘만 선착순 초특가! 야칭 ¥44,000! 중개수수료 무료! 지금 바로 송금 시 즉시 배정!
                    <small>(*열쇠교환비·선불퇴실청소비·소독비·안심서포트비·자체관리비·프로판가스 별도, 환불 절대 불가)</small>
                </button>
                <button type="submit" name="broker" value="back">
                    ← 부동산 유형 선택으로 돌아가기
                </button>
            </form>
        </div>

        <% } %>

        <div class="footer">
            <a href="<%= ctx %>/game?action=restart">처음부터 다시하기</a>
        </div>
    </div>
</div>
</body>
</html>
