package kr.co.deepple.profile.application;

import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import kr.co.deepple.community.application.port.in.FindApprovedProfileExchangeMemberIdsUseCase;
import kr.co.deepple.match.application.port.in.FindMatchedMemberIdsUseCase;
import kr.co.deepple.profile.application.port.in.FindPhotoVisibleMemberIdsUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 다른 회원 프로필 사진 공개 규칙. 사진은 영구 공개 URL이라 이 규칙을 통과한 회원의 사진만 응답한다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProfilePhotoVisibilityService implements FindPhotoVisibleMemberIdsUseCase {

  private final FindMatchedMemberIdsUseCase findMatchedMemberIdsUseCase;
  private final FindApprovedProfileExchangeMemberIdsUseCase
      findApprovedProfileExchangeMemberIdsUseCase;

  @Override
  public Set<Long> findPhotoVisibleIds(long viewerId, Collection<Long> targetIds) {
    Set<Long> visibleIds = new HashSet<>();
    if (targetIds.contains(viewerId)) {
      visibleIds.add(viewerId);
    }
    Set<Long> otherIds =
        targetIds.stream()
            .filter(Objects::nonNull)
            .filter(id -> id != viewerId)
            .collect(Collectors.toCollection(HashSet::new));
    if (otherIds.isEmpty()) {
      return visibleIds;
    }
    Set<Long> matchedIds = findMatchedMemberIdsUseCase.findMatchedMemberIds(viewerId, otherIds);
    visibleIds.addAll(matchedIds);
    otherIds.removeAll(matchedIds);
    if (otherIds.isEmpty()) {
      return visibleIds;
    }
    visibleIds.addAll(
        findApprovedProfileExchangeMemberIdsUseCase.findApprovedProfileExchangeMemberIds(
            viewerId, otherIds));
    return visibleIds;
  }
}
