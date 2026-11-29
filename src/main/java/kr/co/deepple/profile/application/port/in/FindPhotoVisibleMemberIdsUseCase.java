package kr.co.deepple.profile.application.port.in;

import java.util.Collection;
import java.util.Set;

public interface FindPhotoVisibleMemberIdsUseCase {

  /**
   * targetIds 중 viewer가 프로필 사진을 볼 수 있는 회원 ID. viewer 자신, viewer와 매칭이 성사된(MATCHED) 회원, 프로필 교환이
   * 수락된(APPROVE) 회원만 담긴다.
   */
  Set<Long> findPhotoVisibleIds(long viewerId, Collection<Long> targetIds);
}
