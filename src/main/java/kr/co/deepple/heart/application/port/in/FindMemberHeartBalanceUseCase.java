package kr.co.deepple.heart.application.port.in;

public interface FindMemberHeartBalanceUseCase {
  /** 회원의 하트 잔액. 잔액 기록이 없으면 모두 0이다. */
  MemberHeartBalanceSummary findMemberHeartBalance(long memberId);
}
