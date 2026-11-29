package kr.co.deepple.match.application.port.in;

import java.util.Collection;
import java.util.Set;

public interface FindMatchedMemberIdsUseCase {

  /** otherMemberIds 중 회원과 매칭이 성사된(MATCHED) 회원 ID. */
  Set<Long> findMatchedMemberIds(long memberId, Collection<Long> otherMemberIds);
}
