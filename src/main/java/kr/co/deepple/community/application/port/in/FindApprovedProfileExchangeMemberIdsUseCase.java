package kr.co.deepple.community.application.port.in;

import java.util.Collection;
import java.util.Set;

public interface FindApprovedProfileExchangeMemberIdsUseCase {

  /** otherMemberIds 중 회원과 프로필 교환이 수락된(APPROVE) 회원 ID. */
  Set<Long> findApprovedProfileExchangeMemberIds(long memberId, Collection<Long> otherMemberIds);
}
