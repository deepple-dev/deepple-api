package kr.co.deepple.member.application.port.out.spi;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * 다른 회원의 프로필 사진 공개 규칙. 규칙은 profile 모듈이 한 곳에서 구현한다.
 *
 * <p>사진을 내려주는 모든 모듈이 member에 의존하므로, 모듈 순환을 피하려고 여기에 둔다. 관리자 API와 내 사진 조회는 이 규칙을 쓰지 않는다.
 */
public interface ProfilePhotoVisibilityPolicy {

  /**
   * targetIds 중 viewer가 사진을 볼 수 있는 회원 ID. viewer 자신, 매칭 성사(MATCHED), 프로필 교환 수락(APPROVE) 상대만 담긴다.
   */
  Set<Long> findPhotoVisibleIds(long viewerId, Collection<Long> targetIds);

  default boolean isPhotoVisible(long viewerId, long targetId) {
    return findPhotoVisibleIds(viewerId, List.of(targetId)).contains(targetId);
  }
}
