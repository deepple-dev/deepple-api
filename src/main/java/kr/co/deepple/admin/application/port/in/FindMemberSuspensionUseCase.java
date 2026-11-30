package kr.co.deepple.admin.application.port.in;

import java.util.Optional;

public interface FindMemberSuspensionUseCase {
  /** 회원의 정지 상태. 정지되지 않았으면 비어 있다. */
  Optional<MemberSuspension> findMemberSuspension(long memberId);
}
