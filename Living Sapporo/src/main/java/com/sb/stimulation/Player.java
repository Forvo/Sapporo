package com.sb.stimulation;

import java.io.Serializable;

/**
 * 플레이어(워킹홀리데이 참가자)의 상태를 담는 클래스.
 *
 * - 세션(HttpSession)에 "player" 라는 이름으로 저장된다.
 * - 나중에 DB 연동 시 이 클래스의 필드를 그대로 테이블 컬럼으로 옮기면 된다.
 *   (game.sql 의 game_test01 테이블 참고)
 *
 * [진행 단계 (phase)]
 *  - PHASE_VISA    : 출국 전 1단계 - 워킹홀리데이 비자 신청 (불합격 시 즉시 게임오버)
 *  - PHASE_HOUSING : 출국 전 2단계 - 일본 부동산 / 한인 부동산 선택
 *  - PHASE_BROKERS : 출국 전 2-1단계 - 한인 부동산 가명 업체 3곳 중 선택
 *  - PHASE_PLAY    : 2025.06.23 입국 후 2주 간격(24턴) 본편 진행
 *
 * [알바 시급 & 시프트 로직]
 *  - 알바를 시작하면 기본 시급 ¥1,100 으로 시작한다.
 *  - 알바 시작 후 3달간(workMonths <= 3)은 시급 ¥1,100 유지.
 *  - 4개월차부터 매달 정산 시 일본어(50 이상) / 체력(70 이상) 조건 충족마다 시급 +¥50 인상!
 *  - 월수입 = 시급 × 1일 8시간 × 주 근무일수(shiftDays) × 4주
 *  - 알바를 처음 구하거나 이직한 직후, 그리고 매달 시작 시 시프트(주 2~5회)를 선택한다.
 *
 * [난이도 로직]
 *  - 나이 (최소 20세 ~ 최대 30세, 어릴수록 쉬움):
 *      * 20~22세 : 비자 합격률 +10%, 매달 체력 회복 +10, 초기 멘탈 80
 *      * 23~26세 : 비자 합격률  0%, 매달 체력 회복  +5, 초기 멘탈 70
 *      * 27~30세 : 비자 합격률 -10%, 매달 체력 회복  +2, 초기 멘탈 60
 *  - 일본어 실력:
 *      * 상 (70)   : 일상 회화 및 경어 가능
 *      * 중 (40)   : 일반 알바 가능, 경어 부족으로 인한 고충 발생
 *      * 하 (10)   : 히라가나만 읽는 수준 (접객 알바 제한, 고지서/병원 이벤트)
 *      * 못함 (0)  : 알바 아예 불가 (27세 이상 + 못함 = 난이도 극악)
 */
public class Player implements Serializable {

    private static final long serialVersionUID = 1L;

    // ===== 진행 단계 상수 =====
    public static final String PHASE_VISA = "VISA";
    public static final String PHASE_HOUSING = "HOUSING";
    public static final String PHASE_BROKERS = "BROKERS";
    public static final String PHASE_PLAY = "PLAY";

    // ===== 스탯 최소/최대값 =====
    public static final int STAT_MIN = 0;
    public static final int STAT_MAX = 100;

    // ===== 알바 시급·근무 상수 (밸런스 조정 시 여기만 수정) =====
    public static final int BASE_HOURLY_WAGE = 1100;     // 알바 시작 시급 (3달간 유지)
    public static final int HOURS_PER_SHIFT = 4;         // 1회 시프트 근무시간 (4시간)
    public static final int WEEKS_PER_MONTH = 4;         // 월 환산 주 수
    public static final int WAGE_RAISE_STEP = 50;        // 조건 충족당 시급 인상폭 (50엔)
    public static final int RAISE_START_AFTER_MONTHS = 3;// 3달 후(4개월차)부터 인상 시작
    public static final int RAISE_JP_THRESHOLD = 50;     // 시급 인상 일본어 기준
    public static final int RAISE_HEALTH_THRESHOLD = 70; // 시급 인상 체력 기준

    // ===== 삿포로 1인가구 프로판가스 비용 (모든 부동산 공통, 관리비에 포함) =====
    public static final int BASE_PROPANE_GAS = 7000;     // 평시 평균 프로판가스 비용 (겨울엔 2배 = ¥14,000)

    // ===== 기본 정보 =====
    private String name;
    private int age;
    private String jpLevel;     // 캐릭터 생성 시 선택한 일본어 등급 (상/중/하/못함) - 표시용
    private String moneyLevel;  // 캐릭터 생성 시 선택한 금전적 여유 (많음/보통/적음) - 표시용

    // ===== 게임 스탯 =====
    private int money;          // 보유 엔화
    private int jp;             // 일본어 실력
    private int health;         // 체력
    private int mental;         // 멘탈

    // ===== 알바 / 시프트 / 주거 상태 =====
    private boolean hasJob;     // 알바 보유 여부
    private int hourlyWage;     // 현재 시급 (알바 없으면 0)
    private int workMonths;     // 알바 근무 누적 개월 수
    private int shiftDays;      // 주 근무 횟수 (2 ~ 5회)
    private boolean pendingShift; // 시프트 제출(주 근무 횟수 선택) 질문 대기 여부
    private int monthlyRent;    // 월 야칭 (2025년 삿포로역 인근 1K 시세 기준)
    private int baseMgmtFee;    // 기본 공익비·관리비 (여기에 프로판가스 비용이 합산됨)
    private String housingName; // 계약한 부동산/집 이름 (표시용)

    // ===== 진행 상황 =====
    private String phase;       // 현재 진행 단계 (VISA → HOUSING → BROKERS → PLAY)
    private boolean visaFailed; // 비자 불합격 여부 (true 면 즉시 게임오버)
    private boolean deported;   // 전입신고·국민건강보험 미신청 강제 귀국 여부 (true 면 게임오버)
    private int turn;           // 현재 턴 (EventData 목록의 인덱스)

    /**
     * 캐릭터 생성.
     * 나이 / 일본어 등급 / 금전적 여유 에 따라 초기 스탯과 난이도가 결정된다.
     */
    public Player(String name, int age, String jpLevel, String moneyLevel) {
        this.name = name;
        this.age = Math.max(20, Math.min(30, age)); // 최소 20세 ~ 최대 30세
        this.jpLevel = jpLevel;
        this.moneyLevel = moneyLevel;

        // ----- 일본어 등급별 초기 일본어 실력 -----
        if ("상".equals(jpLevel)) {
            this.jp = 70;
        } else if ("중".equals(jpLevel)) {
            this.jp = 40;
        } else if ("하".equals(jpLevel)) {
            this.jp = 10;
        } else {            // "못함" (아예 못함)
            this.jp = 0;
        }

        // ----- 금전적 여유별 초기 자금 (엔화) -----
        if ("많음".equals(moneyLevel)) {
            this.money = 1000000;
        } else if ("보통".equals(moneyLevel)) {
            this.money = 500000;
        } else {            // "적음" 또는 알 수 없는 값
            this.money = 250000;
        }

        // ----- 나이별 초기 체력/멘탈 -----
        this.health = 100;
        if (this.age <= 22) {
            this.mental = 80;
        } else if (this.age <= 26) {
            this.mental = 70;
        } else {
            // 27~30세 + 일본어 아예 못함은 극악 난이도
            this.mental = "못함".equals(jpLevel) ? 55 : 60;
        }

        this.hasJob = false;
        this.hourlyWage = 0;
        this.workMonths = 0;
        this.shiftDays = 4;
        this.pendingShift = false;
        this.monthlyRent = 52000; // 기본값 (계약 시 선택한 부동산 기준으로 덮어씀)
        this.baseMgmtFee = 4000;  // 기본 공익비 (계약 시 덮어씀)
        this.housingName = "";
        this.phase = PHASE_VISA; // 처음에는 비자 신청 단계부터 시작
        this.visaFailed = false;
        this.deported = false;
        this.turn = 0;
    }

    /**
     * 현재 시급과 주 근무 횟수(시프트)로 월수입을 계산한다.
     * 공식: 시급 × 8시간 × 주 근무일수 × 4주
     */
    public int getMonthlyIncome() {
        if (!hasJob) {
            return 0;
        }
        return hourlyWage * HOURS_PER_SHIFT * shiftDays * WEEKS_PER_MONTH;
    }

    /**
     * 알바를 새로 시작하거나 이직할 때 호출된다.
     *  - 처음 알바를 구하면 시급 ¥1,100 으로 시작하고 즉시 시프트 선택 질문(pendingShift)을 띄운다.
     *  - 이미 알바가 있는 상태에서 이직하면 시급이 소폭 오르고 시프트를 다시 정한다.
     */
    public void setMonthlyIncome(int income) {
        if (income <= 0) {
            this.hasJob = false;
            this.hourlyWage = 0;
            this.workMonths = 0;
            this.pendingShift = false;
            return;
        }

        if (!this.hasJob) {
            // 최초 알바 시작: 3달간 시급 ¥1,100
            this.hasJob = true;
            this.hourlyWage = BASE_HOURLY_WAGE;
            this.workMonths = 0;
            this.shiftDays = 4;
        } else {
            // 이직 (예: 3월 호텔 프런트)
            this.hourlyWage = Math.max(this.hourlyWage + 100, 1300);
        }
        // 알바 구함/이직 직후 연계 질문으로 시프트(주 근무 횟수) 선택!
        this.pendingShift = true;
    }

    /**
     * 이벤트에 의한 월수입 증감 (예: 10월 최저임금 인상, 근무 축소 등).
     * 알바가 없는 상태에서는 변화가 없다.
     */
    public void addMonthlyIncome(int delta) {
        if (!this.hasJob) {
            return;
        }
        if (delta > 0) {
            this.hourlyWage += WAGE_RAISE_STEP;
        } else if (delta < 0) {
            this.shiftDays = Math.max(2, this.shiftDays - 1);
        }
    }

    /**
     * 매월 말 정산 시 알바 근무 개월 수를 늘리고,
     * 3달이 지난 뒤부터 일본어 능력(50 이상)과 체력(70 이상)에 따라 시급을 50엔씩 인상한다.
     *
     * @return 이번 달 인상된 시급(0, 50, 100)
     */
    public int processMonthlyWorkAndRaise() {
        if (!this.hasJob) {
            return 0;
        }

        this.workMonths++;
        // 알바 시작 후 3달간(1~3개월차)은 ¥1,100 유지
        if (this.workMonths <= RAISE_START_AFTER_MONTHS) {
            return 0;
        }

        int raise = 0;
        if (this.jp >= RAISE_JP_THRESHOLD) {
            raise += WAGE_RAISE_STEP;
        }
        if (this.health >= RAISE_HEALTH_THRESHOLD) {
            raise += WAGE_RAISE_STEP;
        }
        this.hourlyWage += raise;
        return raise;
    }

    /**
     * 나이에 따른 워홀 비자 합격률 보정치.
     * 어릴수록 유리하고, 27세 이상은 심사가 까다로워진다.
     */
    public double getVisaBonus() {
        if (age <= 22) {
            return 0.10;   // +10%
        } else if (age <= 26) {
            return 0.0;    // 보정 없음
        } else {
            return -0.10;  // -10%
        }
    }

    /**
     * 나이에 따른 매달 자연 체력 회복량.
     * 어릴수록 체력 회복이 빠르다.
     */
    public int getMonthlyHealthRecovery() {
        if (age <= 22) {
            return 10;
        } else if (age <= 26) {
            return 5;
        } else {
            return 2;
        }
    }

    /** 워홀 막차 연령대(27~30세) 여부 */
    public boolean isSeniorAge() {
        return age >= 27;
    }

    /**
     * 나이와 초기 일본어 실력을 조합한 체감 난이도 라벨.
     *  - 나이 많음(27~30) + 일본어 못함 → 🔥 극악
     */
    public String getDifficultyLabel() {
        int score = 0;
        if (age >= 27) {
            score += 2;
        } else if (age >= 23) {
            score += 1;
        }

        if ("못함".equals(jpLevel)) {
            score += 3;
        } else if ("하".equals(jpLevel)) {
            score += 2;
        } else if ("중".equals(jpLevel)) {
            score += 1;
        }

        if (score >= 5) {
            return "🔥 극악";
        } else if (score >= 4) {
            return "어려움";
        } else if (score >= 2) {
            return "보통";
        } else {
            return "쉬움";
        }
    }

    /**
     * 선택지 결과(스탯 변화량)를 적용한다.
     * 일본어/체력/멘탈은 0~100 범위로 자동 보정된다. (돈은 보정하지 않음)
     */
    public void applyChange(int moneyDelta, int jpDelta, int healthDelta, int mentalDelta) {
        this.money += moneyDelta;
        this.jp = clamp(this.jp + jpDelta);
        this.health = clamp(this.health + healthDelta);
        this.mental = clamp(this.mental + mentalDelta);
    }

    /** 값을 STAT_MIN ~ STAT_MAX 범위로 맞춘다. */
    private int clamp(int value) {
        return Math.max(STAT_MIN, Math.min(STAT_MAX, value));
    }

    /** 게임오버 여부 (비자 불합격, 강제 귀국, 돈 마이너스, 체력 0, 멘탈 0) */
    public boolean isGameOver() {
        return visaFailed || deported || money < 0 || health <= 0 || mental <= 0;
    }

    /** 다음 턴(2주 후)으로 넘어간다. */
    public void nextTurn() {
        this.turn++;
    }

    // ===== Getter / Setter =====
    // JSP 에서 ${player.money} 처럼 EL 로 접근할 수 있도록 getter 를 둔다.

    public String getName() { return name; }
    public int getAge() { return age; }
    public String getJpLevel() { return jpLevel; }
    public String getMoneyLevel() { return moneyLevel; }
    public int getMoney() { return money; }
    public int getJp() { return jp; }
    public int getHealth() { return health; }
    public int getMental() { return mental; }
    public boolean isHasJob() { return hasJob; }
    public int getHourlyWage() { return hourlyWage; }
    public int getWorkMonths() { return workMonths; }
    public int getShiftDays() { return shiftDays; }
    /**
     * 겨울철(11월~3월 = 턴 9~18) 여부.
     * 겨울에는 프로판가스 비용이 평시 평균의 2배로 청구된다.
     */
    public boolean isWinterGasSeason() {
        return turn >= 9 && turn <= 18;
    }

    /**
     * 현재 턴 기준 프로판가스 비용 (평시 ¥7,000 / 겨울 2배 ¥14,000).
     */
    public int getPropaneGasCost() {
        return isWinterGasSeason() ? BASE_PROPANE_GAS * 2 : BASE_PROPANE_GAS;
    }

    /**
     * 현재 턴 기준 총 관리비 (기본 공익비 + 프로판가스 비용).
     * 삿포로는 대부분 프로판가스를 사용하므로 모든 부동산 관리비에 포함된다.
     */
    public int getTotalMgmtFee() {
        return baseMgmtFee + getPropaneGasCost();
    }

    public boolean isPendingShift() { return pendingShift; }
    public int getMonthlyRent() { return monthlyRent; }
    public int getBaseMgmtFee() { return baseMgmtFee; }
    public String getHousingName() { return housingName; }
    public String getPhase() { return phase; }
    public boolean isVisaFailed() { return visaFailed; }
    public boolean isDeported() { return deported; }
    public int getTurn() { return turn; }

    public void setShiftDays(int shiftDays) { this.shiftDays = Math.max(2, Math.min(5, shiftDays)); }
    public void setPendingShift(boolean pendingShift) { this.pendingShift = pendingShift; }
    public void setMonthlyRent(int monthlyRent) { this.monthlyRent = monthlyRent; }
    public void setBaseMgmtFee(int baseMgmtFee) { this.baseMgmtFee = baseMgmtFee; }
    public void setHousingName(String housingName) { this.housingName = housingName; }
    public void setPhase(String phase) { this.phase = phase; }
    public void setVisaFailed(boolean visaFailed) { this.visaFailed = visaFailed; }
    public void setDeported(boolean deported) { this.deported = deported; }
}
