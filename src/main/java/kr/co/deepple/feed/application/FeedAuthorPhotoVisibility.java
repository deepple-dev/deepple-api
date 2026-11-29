package kr.co.deepple.feed.application;

import java.util.Collection;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import kr.co.deepple.feed.domain.FeedAuthorStatus;
import kr.co.deepple.member.application.port.out.spi.ProfilePhotoVisibilityPolicy;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 피드·댓글 작성자 사진을 보여 줄지 정한다. 회원 작성자는 회원 사진 공개 규칙({@link ProfilePhotoVisibilityPolicy})을 따르고, 공식 계정은
 * 항상 보인다. 작성자 스냅샷은 피드마다 캐시되므로 보는 사람에 따라 응답을 만들 때 가린다.
 */
@Component
@RequiredArgsConstructor
public class FeedAuthorPhotoVisibility {

  private final ProfilePhotoVisibilityPolicy profilePhotoVisibilityPolicy;

  /** 작성자 중 viewer가 사진을 볼 수 있는 회원 ID. 공식 계정은 담지 않는다({@link #isVisible}에서 항상 보인다). */
  public Set<Long> findVisibleMemberIds(
      long viewerMemberId, Collection<? extends FeedAuthorStatus> authors) {
    Set<Long> memberIds =
        authors.stream()
            .filter(author -> !author.isOfficial())
            .map(FeedAuthorStatus::getMemberId)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
    if (memberIds.isEmpty()) {
      return Set.of();
    }
    return profilePhotoVisibilityPolicy.findPhotoVisibleIds(viewerMemberId, memberIds);
  }

  public boolean isVisible(long viewerMemberId, FeedAuthorStatus author) {
    return isVisible(author, findVisibleMemberIds(viewerMemberId, Set.of(author)));
  }

  public static boolean isVisible(FeedAuthorStatus author, Set<Long> visibleMemberIds) {
    return author.isOfficial()
        || (author.getMemberId() != null && visibleMemberIds.contains(author.getMemberId()));
  }
}
