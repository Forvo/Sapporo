package com.sb.stimulation;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;

/**
 * 게임 진행 컨트롤러.
 *
 * [전체 흐름]
 *  1) userInfo.jsp 폼 → POST /game (userName, userAge, userJP, userMoney)
 *       → Player 생성 (phase = VISA) → GET /game
 *  2) 출국 전 준비 (prep.jsp)
 *       - 1단계 VISA    : POST /game (visaQuarter) → 2024~2025 합격률 판정
 *                          * 합격 → phase = HOUSING
 *                          * 불합격 → visaFailed = true → 즉시 게임오버 (ending.jsp)
 *       - 2단계 HOUSING : POST /game (agencyType)
 *                          * 일본 부동산("japan") → 워홀 비자 처리 불가 안내 후 HOUSING 유지
 *                          * 한인 부동산("korean") → phase = BROKERS
 *       - 2-1단계 BROKERS : POST /game (broker)
 *                          * 가명 업체 3곳 중 선택 (1곳은 악덕 부동산) → phase = PLAY
 *  3) 본편 진행 (q/q1.jsp)
 *       - GET /game → 현재 턴 이벤트 표시
 *       - POST /game (choice=번호) → 선택 효과 + 월말 정산 → 다음 턴 → GET /game
 *  4) 종료 (ending.jsp)
 *       - 게임오버(비자 탈락 / 자금·체력·멘탈 바닥) 또는 12턴 완료 시 표시
 *  5) GET /game?action=restart → 세션 초기화 후 처음 화면(/main)으로
 *
 * ※ POST 처리 후 항상 GET 으로 리다이렉트(PRG 패턴)하여
 *    새로고침 시 같은 선택이 중복 적용되는 것을 막는다.
 */
@WebServlet("/game")
public class GameC extends HttpServlet {

    // ===== 밸런스 관련 상수 (수정 시 여기만 바꾸면 됨) =====

    /** 매달 나가는 기본 생활비 (식비·전기·수도·통신비, 엔화 — 야칭·관리비 별도) */
    private static final int MONTHLY_LIVING_COST = 35000;

    /** 매달 자연 회복되는 체력 */
    private static final int MONTHLY_HEALTH_RECOVERY = 5;

    /** 이름 최대 길이 (game.sql 의 g_userName varchar2(10 char) 에 맞춤) */
    private static final int NAME_MAX_LENGTH = 10;

    // ===== 2024~2025년 워홀 비자 합격률 (주한일본대사관 서울 기준 참고) =====
    private static final double VISA_RATE_2024_Q4 = 0.68; // 2024년 4분기 약 68%
    private static final double VISA_RATE_2025_Q1 = 0.49; // 2025년 1분기 약 49%
    private static final double VISA_RATE_2025_Q2 = 0.35; // 2025년 2분기 약 35%

    // ===== 화면 경로 =====
    private static final String VIEW_PREP = "/prep.jsp";
    private static final String VIEW_PLAY = "/q/q1.jsp";
    private static final String VIEW_ENDING = "/ending.jsp";

    /**
     * 화면 표시.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession();

        // ----- 다시 시작 -----
        if ("restart".equals(request.getParameter("action"))) {
            session.invalidate();
            response.sendRedirect(request.getContextPath() + "/main");
            return;
        }

        // ----- 캐릭터가 없으면 캐릭터 생성 화면으로 -----
        Player player = (Player) session.getAttribute("player");
        if (player == null) {
            response.sendRedirect(request.getContextPath() + "/main");
            return;
        }

        // ----- 직전 선택 결과 문구 (한 번만 보여주고 세션에서 삭제) -----
        Object lastResult = session.getAttribute("lastResult");
        session.removeAttribute("lastResult");
        request.setAttribute("lastResult", lastResult);
        request.setAttribute("player", player);

        // ----- 엔딩 조건: 게임오버(비자 탈락 포함) 또는 마지막 턴 종료 -----
        if (player.isGameOver() || player.getTurn() >= EventData.size()) {
            String[] ending = decideEnding(player);
            request.setAttribute("endingTitle", ending[0]);
            request.setAttribute("endingDesc", ending[1]);
            request.getRequestDispatcher(VIEW_ENDING).forward(request, response);
            return;
        }

        // ----- 출국 전 준비 단계 (비자 신청 / 집 구하기) -----
        if (!Player.PHASE_PLAY.equals(player.getPhase())) {
            request.getRequestDispatcher(VIEW_PREP).forward(request, response);
            return;
        }

        // ----- 본편: 현재 턴 이벤트 (또는 알바 시프트 제출 추가 질문) 표시 -----
        int totalLivingCost = MONTHLY_LIVING_COST + player.getMonthlyRent() + player.getTotalMgmtFee();
        MonthEvent currentEvent = EventData.get(player.getTurn(), player);

        if (player.isPendingShift() && player.isHasJob()) {
            // 알바 구한 직후 / 매달 시작 시프트 제출 화면
            request.setAttribute("event", buildShiftEvent(currentEvent, player));
            request.setAttribute("isShiftStep", Boolean.TRUE);
        } else {
            request.setAttribute("event", currentEvent);
            request.setAttribute("isShiftStep", Boolean.FALSE);
        }
        request.setAttribute("totalTurns", EventData.size());
        request.setAttribute("livingCost", totalLivingCost);
        request.setAttribute("baseLivingCost", MONTHLY_LIVING_COST);
        request.getRequestDispatcher(VIEW_PLAY).forward(request, response);
    }

    /**
     * 캐릭터 생성 / 출국 전 준비 / 본편 선택지 처리.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        // 한글 파라미터 깨짐 방지 (getParameter 호출 전에 설정해야 함)
        request.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession();

        if (request.getParameter("shiftDays") != null) {
            // 알바 시프트 제출 (주 몇 회 근무할지 선택)
            handleShift(request, session);
        } else if (request.getParameter("choice") != null) {
            // 본편 선택지 버튼
            handleChoice(request, session);
        } else if (request.getParameter("visaQuarter") != null) {
            // 출국 전 1단계: 워홀 비자 신청
            handleVisa(request, session);
        } else if (request.getParameter("agencyType") != null) {
            // 출국 전 2단계: 일본 부동산 vs 한인 부동산
            handleAgencyType(request, session);
        } else if (request.getParameter("broker") != null) {
            // 출국 전 2-1단계: 한인 부동산 업체 3곳 중 선택
            handleBroker(request, session);
        } else if (request.getParameter("userName") != null) {
            // 캐릭터 생성 폼 제출
            createPlayer(request, session);
        }

        // 처리 후 항상 GET /game 으로 이동 (PRG 패턴)
        response.sendRedirect(request.getContextPath() + "/game");
    }

    /**
     * 캐릭터 생성 폼 값으로 Player 를 만들어 세션에 저장한다.
     */
    private void createPlayer(HttpServletRequest request, HttpSession session) {
        String name = sanitizeName(request.getParameter("userName"));
        int age = parseIntOrDefault(request.getParameter("userAge"), 20);
        String jpLevel = request.getParameter("userJP");
        String moneyLevel = request.getParameter("userMoney");

        session.setAttribute("player", new Player(name, age, jpLevel, moneyLevel));
        session.removeAttribute("lastResult");
    }

    /**
     * [출국 전 1단계] 워킹홀리데이 비자 심사.
     * 선택한 분기의 2024~2025년 실제 합격률에 따라 합격/불합격이 결정된다.
     * 불합격 시 즉시 게임오버.
     */
    private void handleVisa(HttpServletRequest request, HttpSession session) {
        Player player = (Player) session.getAttribute("player");
        if (player == null || !Player.PHASE_VISA.equals(player.getPhase())) {
            return;
        }

        String quarter = request.getParameter("visaQuarter");
        double rate;
        String label;

        if ("2024Q4".equals(quarter)) {
            rate = VISA_RATE_2024_Q4;
            label = "2024년 4분기";
        } else if ("2025Q1".equals(quarter)) {
            rate = VISA_RATE_2025_Q1;
            label = "2025년 1분기";
        } else if ("2025Q2".equals(quarter)) {
            rate = VISA_RATE_2025_Q2;
            label = "2025년 2분기";
        } else {
            return;
        }

        // 확률 판정 (나이별 보정치 적용: 어릴수록 유리, 27세 이상 불리)
        double finalRate = Math.max(0.05, Math.min(0.95, rate + player.getVisaBonus()));
        if (Math.random() < finalRate) {
            player.setPhase(Player.PHASE_HOUSING);
            session.setAttribute("lastResult",
                    "🎉 [" + label + "] 워킹홀리데이 비자에 합격했습니다! 이제 출국 전에 삿포로에서 지낼 집을 구해야 합니다.");
        } else {
            player.setVisaFailed(true);
            session.setAttribute("lastResult",
                    "😢 [" + label + "] 아쉽게도 워킹홀리데이 비자 심사에서 탈락했습니다.");
        }
        session.setAttribute("player", player);
    }

    /**
     * [출국 전 2단계] 부동산 유형 선택 (일본 현지 부동산 vs 한인 부동산).
     * 일본 부동산을 고르면 워홀 비자 처리 불가 안내 후 다시 선택 화면으로 돌아간다.
     */
    private void handleAgencyType(HttpServletRequest request, HttpSession session) {
        Player player = (Player) session.getAttribute("player");
        if (player == null || !Player.PHASE_HOUSING.equals(player.getPhase())) {
            return;
        }

        String type = request.getParameter("agencyType");
        if ("japan".equals(type)) {
            // 일본 부동산 거절 → PHASE_HOUSING 유지 (다시 선택지로 돌아감)
            session.setAttribute("lastResult",
                    "😥 일본 현지 부동산: \"죄송합니다. 워킹홀리데이 비자는 처리 방법을 몰라서 계약 진행이 어렵습니다.\" …다른 방법을 찾아보자.");
        } else if ("korean".equals(type)) {
            // 한인 부동산 → 가명 업체 3곳 선택 단계로 이동
            player.setPhase(Player.PHASE_BROKERS);
            session.setAttribute("lastResult",
                    "한인 부동산 3곳에 문의해 조건을 받아봤다. 꼼꼼히 읽어보고 계약할 곳을 고르자.");
        }
        session.setAttribute("player", player);
    }

    /**
     * [출국 전 2-1단계] 한인 부동산 가명 업체 3곳 중 선택.
     * - hokkaido  : 북해도 하우스 (무난하고 정직한 조건)
     * - sapporo   : 삿포로 홈즈 (비싸지만 쾌적한 역세권)
     * - snowdream : 스노우 드림 부동산 (악덕 부동산 - 숨겨진 비용 + 매달 추가 월세 + 멘탈 하락)
     * - back      : 부동산 유형 선택 화면으로 되돌아가기
     */
    private void handleBroker(HttpServletRequest request, HttpSession session) {
        Player player = (Player) session.getAttribute("player");
        if (player == null || !Player.PHASE_BROKERS.equals(player.getPhase())) {
            return;
        }

        String broker = request.getParameter("broker");
        if ("back".equals(broker)) {
            player.setPhase(Player.PHASE_HOUSING);
            session.setAttribute("player", player);
            return;
        }

        if ("hokkaido".equals(broker)) {
            // 1) 북해도 하우스: 2025년 삿포로역 인근 표준 1K (야칭 ¥52,000 + 공익비 ¥4,000 + 프로판가스 ¥7,000)
            player.applyChange(-120000, 0, 0, 5);
            player.setMonthlyRent(52000);
            player.setBaseMgmtFee(4000);
            player.setHousingName("북해도 하우스");
            session.setAttribute("lastResult",
                    "🏠 [북해도 하우스] 삿포로역 인근 1K 계약 완료! 초기비용 ¥120,000 / 야칭 ¥52,000 + 관리비 ¥11,000(프로판가스 포함, 겨울철 가스비 2배). 이제 삿포로로 출국한다!");
        } else if ("sapporo".equals(broker)) {
            // 2) 삿포로 홈즈: 삿포로역 도보 5분 신축·오토록 1K (야칭 ¥64,000 + 공익비 ¥6,000 + 프로판가스 ¥7,000)
            player.applyChange(-200000, 0, 5, 10);
            player.setMonthlyRent(64000);
            player.setBaseMgmtFee(6000);
            player.setHousingName("삿포로 홈즈");
            session.setAttribute("lastResult",
                    "🏠 [삿포로 홈즈] 역세권 신축 1K 계약 완료! 초기비용 ¥200,000 / 야칭 ¥64,000 + 관리비 ¥13,000(프로판가스 포함, 겨울철 가스비 2배). 든든한 마음으로 출국한다!");
        } else if ("snowdream".equals(broker)) {
            // 3) 스노우 드림 부동산 (악덕): 저렴한 야칭(¥44,000)으로 유혹하지만 수상한 관리비 ¥15,000 + 프로판가스 ¥7,000 청구!
            player.applyChange(-180000, 0, 0, -15);
            player.setMonthlyRent(44000);
            player.setBaseMgmtFee(15000);
            player.setHousingName("스노우 드림 부동산");
            session.setAttribute("lastResult",
                    "😱 [스노우 드림 부동산] 계약서에 도장을 찍고 보니 열쇠교환비·선불 청소비에 매달 수상한 관리비 ¥15,000 + 프로판가스비까지 덕지덕지… 초기비용 ¥180,000 / 야칭 ¥44,000 + 관리비 ¥22,000(겨울철 가스비 2배)!");
        } else {
            return;
        }

        // 계약 완료 → 본편(2025년 6월 23일 입국)으로 진입
        player.setPhase(Player.PHASE_PLAY);
        session.setAttribute("player", player);
    }

    /**
     * 시프트 제출(주 근무 횟수 선택) 화면용 이벤트를 동적으로 생성한다.
     * 현재 시급 기준으로 각 주 근무 횟수별 예상 월수입을 함께 안내한다.
     */
    private MonthEvent buildShiftEvent(MonthEvent baseEvent, Player p) {
        int wage = p.getHourlyWage();
        int perDayPerMonth = wage * Player.HOURS_PER_SHIFT * Player.WEEKS_PER_MONTH;

        String wageInfo = (p.getWorkMonths() < Player.RAISE_START_AFTER_MONTHS)
                ? "알바 시작 후 3달간은 기본 시급 ¥" + String.format("%,d", wage) + "이 적용됩니다. (현재 근무 "
                  + p.getWorkMonths() + "개월 / 3달 이후 일본어·체력에 따라 시급 ¥50씩 인상)"
                : "현재 시급 ¥" + String.format("%,d", wage)
                  + " (일본어 50 이상 / 체력 70 이상 달성 시 매달 시급 ¥50씩 인상!)";

        MonthEvent shiftEvent = new MonthEvent(
                baseEvent.getDateLabel(),
                baseEvent.getSeason(),
                "📅 이번 달 알바 시프트 제출",
                wageInfo,
                "점장님이 이번 달 시프트 희망표를 제출해 달라고 한다. 1회 근무는 "
                        + Player.HOURS_PER_SHIFT + "시간 기준이다.",
                "주에 몇 번 시프트에 들어갈까?");

        shiftEvent
                .add(new MonthEvent.Choice(
                        "주 2회 (여유롭게) — 예상 월수입 ¥" + String.format("%,d", perDayPerMonth * 2) + " / 체력·멘탈 회복",
                        "", 0, 0, 10, 10))
                .add(new MonthEvent.Choice(
                        "주 3회 (적당히) — 예상 월수입 ¥" + String.format("%,d", perDayPerMonth * 3) + " / 균형 잡힌 생활",
                        "", 0, 0, 5, 5))
                .add(new MonthEvent.Choice(
                        "주 4회 (표준) — 예상 월수입 ¥" + String.format("%,d", perDayPerMonth * 4) + " / 일본어 소폭 상승",
                        "", 0, 2, 0, 0))
                .add(new MonthEvent.Choice(
                        "주 5회 (풀근무) — 예상 월수입 ¥" + String.format("%,d", perDayPerMonth * 5) + " / 고수입, 체력·멘탈 소모",
                        "", 0, 4, -15, -5));

        return shiftEvent;
    }

    /**
     * 알바 시프트(주 2~5회) 선택을 처리한다.
     * 턴은 소모하지 않으며, 선택 후 바로 해당 달의 본편 이벤트로 이어진다.
     */
    private void handleShift(HttpServletRequest request, HttpSession session) {
        Player player = (Player) session.getAttribute("player");
        if (player == null || !player.isHasJob() || !player.isPendingShift()) {
            return;
        }

        int days = parseIntOrDefault(request.getParameter("shiftDays"), 4);
        if (days < 2 || days > 5) {
            return;
        }

        player.setShiftDays(days);
        player.setPendingShift(false);

        // 주 근무 횟수에 따른 체력/멘탈/일본어 효과 적용
        String desc;
        if (days == 2) {
            player.applyChange(0, 0, 10, 10);
            desc = "여유롭게 주 2회 시프트를 제출했다. 개인 시간이 넉넉하다!";
        } else if (days == 3) {
            player.applyChange(0, 0, 5, 5);
            desc = "무리하지 않고 주 3회 시프트를 제출했다.";
        } else if (days == 4) {
            player.applyChange(0, 2, 0, 0);
            desc = "탄탄하게 주 4회 시프트를 제출했다. 생활비 걱정이 줄어든다!";
        } else {
            player.applyChange(0, 4, -15, -5);
            desc = "돈을 바짝 모으기 위해 주 5회 풀근무 시프트를 제출했다! 몸이 뻐근하다…";
        }

        session.setAttribute("lastResult",
                "📅 " + desc + " (시급 ¥" + String.format("%,d", player.getHourlyWage())
                + " · 예상 월수입 ¥" + String.format("%,d", player.getMonthlyIncome()) + ")");
        session.setAttribute("player", player);
    }

    /**
     * 본편 선택지를 처리한다.
     *  1) 선택지 효과 적용
     *  2) 월말 정산 (월수입 - (기본 생활비 + 추가 월세), 체력 자연 회복, 3달 이후 시급 인상)
     *  3) 다음 턴으로 이동 (매달 시작 시 알바가 있으면 시프트 제출 활성화)
     */
    private void handleChoice(HttpServletRequest request, HttpSession session) {
        Player player = (Player) session.getAttribute("player");
        if (player == null || player.isGameOver()
                || !Player.PHASE_PLAY.equals(player.getPhase())
                || player.isPendingShift()) {
            return;
        }

        MonthEvent event = EventData.get(player.getTurn(), player);
        if (event == null) {
            return; // 이미 마지막 턴을 지난 상태
        }

        // 선택지 번호 검증 (조작된 값 방지)
        List<MonthEvent.Choice> choices = event.getChoices();
        int index = parseIntOrDefault(request.getParameter("choice"), -1);
        if (index < 0 || index >= choices.size()) {
            return;
        }

        // 1) 선택지 효과 적용 (일본어 요구치 충족 여부에 따라 성공/실패 문구 반환)
        MonthEvent.Choice choice = choices.get(index);
        String choiceResult = choice.applyTo(player);

        // ----- 턴 0 특수 판정: 전입신고·국민건강보험 미신청 시 3주 뒤 강제 귀국 -----
        // (턴 0 의 0번 선택지가 "구청에 가서 전입신고와 국민건강보험 가입부터 끝낸다")
        if (player.getTurn() == 0 && index != 0) {
            player.setDeported(true);
            session.setAttribute("lastResult",
                    choiceResult + " …하지만 전입신고와 국민건강보험 가입 신청을 하지 않아, 3주 뒤에 불법체류로 인해 강제 귀국 당했습니다!");
            session.setAttribute("player", player);
            return;
        }

        // 2) 2주 단위 진행: 2턴마다(홀수 턴 종료 시 = 1달 경과) 월말 정산 실행
        //    (턴 0~23 중 홀수 턴 1, 3, 5, ..., 23 종료 시 총 12회 정산)
        int currentTurn = player.getTurn();
        String result;
        boolean monthEnded = (currentTurn % 2 == 1);
        if (monthEnded) {
            int income = player.getMonthlyIncome();
            int rent = player.getMonthlyRent();
            int mgmt = player.getTotalMgmtFee(); // 기본 공익비 + 프로판가스 (겨울철 가스 2배)
            int totalCost = MONTHLY_LIVING_COST + rent + mgmt;
            int healthRecovery = player.getMonthlyHealthRecovery();
            player.applyChange(income - totalCost, 0, healthRecovery, 0);

            // 알바 근무 개월 수 증가 및 3달 이후 시급 인상 판정 (일본어/체력별 +50엔)
            int wageRaise = player.processMonthlyWorkAndRaise();
            String raiseMsg = wageRaise > 0
                    ? " / 🌟 실력과 체력을 인정받아 시급이 ¥" + wageRaise + " 올랐습니다! (현재 시급 ¥"
                      + String.format("%,d", player.getHourlyWage()) + ")"
                    : "";

            String winterTag = player.isWinterGasSeason() ? " · 겨울 프로판가스 2배 적용" : "";
            result = choiceResult
                    + " (월말 정산: 수입 ¥" + String.format("%,d", income)
                    + " - 총지출 ¥" + String.format("%,d", totalCost)
                    + " [야칭 ¥" + String.format("%,d", rent)
                    + " + 관리비 ¥" + String.format("%,d", mgmt)
                    + " + 생활비 ¥" + String.format("%,d", MONTHLY_LIVING_COST) + winterTag + "]"
                    + ", 체력 +" + healthRecovery + ")" + raiseMsg;
        } else {
            result = choiceResult + " (2주 경과 — 다음 턴에 월말 정산이 진행됩니다)";
        }

        // 3) 다음 턴 (2주 후)
        player.nextTurn();

        // 매달 정산이 끝나고 새 달이 시작될 때, 알바가 있으면 시프트 제출 질문 활성화!
        if (monthEnded && player.isHasJob() && !player.isGameOver() && player.getTurn() < EventData.size()) {
            player.setPendingShift(true);
        }

        session.setAttribute("lastResult", result);

        // 세션에 변경사항 반영 (일부 WAS 의 세션 복제 환경 대비)
        session.setAttribute("player", player);
    }

    /**
     * 최종 스탯으로 엔딩을 결정한다.
     * 엔딩을 추가/수정하려면 이 메서드의 조건문을 고치면 된다.
     * (위에서부터 먼저 만족하는 조건이 적용됨)
     *
     * @return [0] 엔딩 제목, [1] 엔딩 설명
     */
    private String[] decideEnding(Player p) {
        // ----- 출국 전 비자 탈락 -----
        if (p.isVisaFailed()) {
            return new String[]{"워홀 비자 탈락… 출국 무산",
                    "치열한 경쟁률을 뚫지 못하고 비자 심사에서 떨어졌다. 서류를 다시 가다듬어 다음 분기에 재도전해 보자!"};
        }

        // ----- 입국 후 전입신고·국민건강보험 미신청 강제 귀국 -----
        if (p.isDeported()) {
            return new String[]{"불법체류 강제 귀국",
                    "전입신고와 국민건강보험 가입 신청을 하지 않아 3주 뒤에 불법체류로 인해 강제 귀국 당했습니다."};
        }

        // ----- 게임오버 엔딩 (조기 귀국) -----
        if (p.getMoney() < 0) {
            return new String[]{"자금 바닥… 조기 귀국",
                    "생활비를 감당하지 못해 예정보다 일찍 한국으로 돌아가게 되었다."};
        }
        if (p.getHealth() <= 0) {
            return new String[]{"체력 고갈… 조기 귀국",
                    "무리한 생활로 몸이 버티지 못했다. 건강이 최우선이다."};
        }
        if (p.getMental() <= 0) {
            return new String[]{"향수병… 조기 귀국",
                    "외로움과 스트레스가 쌓여 결국 귀국을 결심했다."};
        }

        // ----- 정상 귀국 엔딩 (2026년 6월 23일) -----
        if (p.getJp() >= 70 && p.getMoney() >= 500000) {
            return new String[]{"삿포로 마스터",
                    "일본어도 능숙해지고 돈도 모았다. 완벽한 워킹홀리데이였다!"};
        }
        if (p.getJp() >= 70) {
            return new String[]{"일본어 능통자",
                    "1년 사이 일본어 실력이 몰라보게 늘었다. 이 경험은 큰 무기가 될 것이다."};
        }
        if (p.getMoney() >= 600000) {
            return new String[]{"알뜰 저축왕",
                    "열심히 일하고 아껴 쓴 덕분에 두둑한 자금을 들고 귀국한다."};
        }
        if (p.getMental() >= 80) {
            return new String[]{"추억 부자",
                    "돈은 많이 못 모았지만 평생 잊지 못할 추억을 잔뜩 안고 돌아간다."};
        }
        return new String[]{"무난한 1년",
                "크고 작은 일들이 있었지만 무사히 1년을 마쳤다. 수고했어!"};
    }

    // ===== 유틸 =====

    /** 숫자 변환 실패 시 기본값 반환 */
    private int parseIntOrDefault(String value, int defaultValue) {
        try {
            return Integer.parseInt(value.trim());
        } catch (Exception e) {
            return defaultValue;
        }
    }

    /**
     * 이름 정리: 공백 제거, 길이 제한, HTML 특수문자 치환(XSS 방지).
     * 빈 값이면 "무명" 으로 처리.
     */
    private String sanitizeName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return "무명";
        }
        String n = name.trim();
        if (n.length() > NAME_MAX_LENGTH) {
            n = n.substring(0, NAME_MAX_LENGTH);
        }
        return n.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
