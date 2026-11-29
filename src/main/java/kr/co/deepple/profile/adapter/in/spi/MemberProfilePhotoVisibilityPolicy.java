package kr.co.deepple.profile.adapter.in.spi;

import java.util.Collection;
import java.util.Set;
import kr.co.deepple.member.application.port.out.spi.ProfilePhotoVisibilityPolicy;
import kr.co.deepple.profile.application.port.in.FindPhotoVisibleMemberIdsUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MemberProfilePhotoVisibilityPolicy implements ProfilePhotoVisibilityPolicy {

  private final FindPhotoVisibleMemberIdsUseCase findPhotoVisibleMemberIdsUseCase;

  @Override
  public Set<Long> findPhotoVisibleIds(long viewerId, Collection<Long> targetIds) {
    return findPhotoVisibleMemberIdsUseCase.findPhotoVisibleIds(viewerId, targetIds);
  }
}
