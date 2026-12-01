package com.sb.stimulation;

import java.util.ArrayList;
import java.util.List;

/**
 * 한 달(한 턴)에 발생하는 이벤트.
 *
 * 화면(q/q1.jsp) 구성과 1:1로 대응된다.
 *  - dateLabel : 상단에 표시할 날짜 (예: "2025년 6월 23일")
 *  - season    : 계절 테마 (SPRING / SUMMER / AUTUMN / WINTER)
 *                → body 의 class("season-summer" 등)와 배너 이미지(images/summer.jpg 등)를 결정
 *  - title     : 이벤트 제목
 *  - news      : "이달의 홋카이도 뉴스" 박스에 표시할 실제 사건/뉴스 요약 (없으면 null)
 *  - situation : .situation 영역에 표시할 상황 설명
 *  - question  : .question 영역에 표시할 질문
 *  - choices   : .answer 영역에 표시할 선택지 목록
 *
 * 이벤트 내용은 EventData 클래스에서 작성한다.
 */
public class MonthEvent {

    // ===== 계절 상수 (CSS 클래스명 / 이미지 파일명과 동일하게 맞춰야 함) =====
    public static final String SPRING = "spring";
    public static final String SUMMER = "summer";
    public static final String AUTUMN = "autumn";
    public static final String WINTER = "winter";

    private final String dateLabel;
    private final String season;
    private final String title;
    private final String news;
    private final String situation;
    private final String question;
    private final List<Choice> choices = new ArrayList<>();

    public MonthEvent(String dateLabel, String season, String title,
                      String news, String situation, String question) {
        this.dateLabel = dateLabel;
        this.season = season;
        this.title = title;
        this.news = news;
        this.situation = situation;
        this.question = question;
    }

    /**
     * 선택지 추가 (체이닝 가능).
     * 예) new MonthEvent(...).add(new Choice(...)).add(new Choice(...));
     */
    public MonthEvent add(Choice choice) {
        this.choices.add(choice);
        return this;
    }

    public String getDateLabel() { return dateLabel; }
    public String getSeason() { return season; }
    public String getTitle() { return title; }
    public String getNews() { return news; }
    public String getSituation() { return situation; }
    public String getQuestion() { return question; }
    public List<Choice> getChoices() { return choices; }

    /**
     * 선택지 하나.
     *
     * [생성자 인자]
     *  - text        : 버튼에 표시할 문구
     *  - result      : 선택 후 다음 화면에 표시할 결과 문구
     *  - moneyDelta  : 돈 변화량 (엔화, +/-)
     *  - jpDelta     : 일본어 변화량
     *  - healthDelta : 체력 변화량
     *  - mentalDelta : 멘탈 변화량
     *
     * [선택 옵션 - 체이닝으로 붙임]
     *  - .setIncome(160000)  : 월수입을 이 값으로 "변경" (알바 구하기 / 이직)
     *  - .raiseIncome(5000)  : 월수입을 이 값만큼 "증감" (시급 인상 / 근무 축소)
     *  - .requireJp(minJp, failResult, fMoney, fJp, fHealth, fMental)
     *                        : 일본어 실력이 minJp 미만이면 실패 결과와 스탯을 적용 (월수입 변경 없음)
     */
    public static class Choice {

        /** newIncome 이 이 값이면 월수입을 바꾸지 않는다. */
        private static final int KEEP_INCOME = -1;

        private final String text;
        private final String result;
        private final int moneyDelta;
        private final int jpDelta;
        private final int healthDelta;
        private final int mentalDelta;
        private int newIncome = KEEP_INCOME;   // 월수입 변경값
        private int incomeDelta = 0;           // 월수입 증감값

        // ----- 일본어 실력 요구 조건 (선택) -----
        private int minJp = 0;
        private String failResult;
        private int failMoneyDelta;
        private int failJpDelta;
        private int failHealthDelta;
        private int failMentalDelta;

        public Choice(String text, String result,
                      int moneyDelta, int jpDelta, int healthDelta, int mentalDelta) {
            this.text = text;
            this.result = result;
            this.moneyDelta = moneyDelta;
            this.jpDelta = jpDelta;
            this.healthDelta = healthDelta;
            this.mentalDelta = mentalDelta;
        }

        /** 월수입을 지정한 값으로 바꾼다. (알바 구하기 / 이직) */
        public Choice setIncome(int income) {
            this.newIncome = income;
            return this;
        }

        /** 월수입을 지정한 값만큼 올리거나(+) 내린다(-). */
        public Choice raiseIncome(int delta) {
            this.incomeDelta = delta;
            return this;
        }

        /**
         * 일본어 요구치를 설정한다.
         * 플레이어의 일본어가 minJp 미만이면 실패 분기(failResult, fail*Delta)가 적용되며
         * setIncome / raiseIncome 은 적용되지 않는다.
         */
        public Choice requireJp(int minJp, String failResult,
                                int failMoneyDelta, int failJpDelta,
                                int failHealthDelta, int failMentalDelta) {
            this.minJp = minJp;
            this.failResult = failResult;
            this.failMoneyDelta = failMoneyDelta;
            this.failJpDelta = failJpDelta;
            this.failHealthDelta = failHealthDelta;
            this.failMentalDelta = failMentalDelta;
            return this;
        }

        /**
         * 이 선택지의 효과를 플레이어에게 적용하고, 화면에 표시할 결과 문구를 반환한다.
         */
        public String applyTo(Player player) {
            if (minJp > 0 && player.getJp() < minJp) {
                player.applyChange(failMoneyDelta, failJpDelta, failHealthDelta, failMentalDelta);
                return failResult;
            }

            player.applyChange(moneyDelta, jpDelta, healthDelta, mentalDelta);
            if (newIncome != KEEP_INCOME) {
                player.setMonthlyIncome(newIncome);
            }
            if (incomeDelta != 0) {
                player.addMonthlyIncome(incomeDelta);
            }
            return result;
        }

        public String getText() { return text; }
        public String getResult() { return result; }
        public int getMoneyDelta() { return moneyDelta; }
        public int getJpDelta() { return jpDelta; }
        public int getHealthDelta() { return healthDelta; }
        public int getMentalDelta() { return mentalDelta; }
    }
}
