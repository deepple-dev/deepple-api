package kr.co.deepple.heart.application.port.in;

/** 회원의 하트 잔액. 다른 도메인이 잔액을 보여 줄 때 쓴다. */
public record MemberHeartBalanceSummary(
    long purchaseHeartBalance, long missionHeartBalance, long totalHeartBalance) {}
