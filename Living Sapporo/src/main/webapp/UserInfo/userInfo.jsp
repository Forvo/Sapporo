<%--
    캐릭터 생성 화면 (MainC 의 GET /main 에서 forward 됨)
    제출 → POST /game (GameC.createPlayer)

    [파라미터]
     - userName  : 이름 (최대 10자)
     - userAge   : 나이 (워홀 비자 연령 18~30세)
     - userJP    : 일본어 실력 (상/중/하)  → 초기 일본어 수치 결정 (Player 생성자)
     - userMoney : 금전적 여유 (많음/보통/적음) → 초기 자금 결정 (Player 생성자)
--%>
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<% String ctx = request.getContextPath(); %>
<html>
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Living Sapporo - 캐릭터 만들기</title>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css">
</head>
<body class="season-summer">
    <div class="container">
        <div class="banner" style="background-image: url('<%= ctx %>/images/title.jpg')">
            <span class="banner-label">출국 준비</span>
        </div>

        <div class="content" id="info">
            <h2>워킹홀리데이 준비</h2>
            <p>삿포로로 떠날 나를 소개해 주세요.</p>

            <form action="<%= ctx %>/game" method="post">
                <div class="form-grid">
                    <div>
                        <label for="userName">이름</label>
                        <input id="userName" name="userName" maxlength="10" required placeholder="최대 10자">
                    </div>
                    <div>
                        <label for="userAge">나이 (20~30세 · 어릴수록 쉬움)</label>
                        <input id="userAge" name="userAge" type="number" min="20" max="30" value="25" required>
                    </div>
                    <div>
                        <label for="userJP">일본어 실력</label>
                        <select id="userJP" name="userJP">
                            <option value="상">상 - 일상 회화·경어 가능</option>
                            <option value="중" selected>중 - 일반 회화 가능 (경어는 서툼)</option>
                            <option value="하">하 - 히라가나만 읽는 정도</option>
                            <option value="못함">아예 못함 - 알바 불가 (극악)</option>
                        </select>
                    </div>
                    <div>
                        <label for="userMoney">금전적 여유</label>
                        <select id="userMoney" name="userMoney">
                            <option value="많음">많음 - ¥1,000,000</option>
                            <option value="보통" selected>보통 - ¥500,000</option>
                            <option value="적음">적음 - ¥250,000</option>
                        </select>
                    </div>
                </div>

                <div class="form-actions">
                    <button class="btn" type="submit">✈ 삿포로로 출발!</button>
                </div>
            </form>
        </div>
    </div>
</body>
</html>
