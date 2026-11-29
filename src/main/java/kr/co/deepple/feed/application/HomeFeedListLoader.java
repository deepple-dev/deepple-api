package kr.co.deepple.feed.application;

import java.util.List;
import java.util.stream.Stream;
import kr.co.deepple.common.lock.DistributedLockTemplate;
import kr.co.deepple.feed.application.dto.HomeFeedSortKey;
import kr.co.deepple.feed.application.port.out.FeedRepository;
import kr.co.deepple.feed.application.port.out.HomeFeedCacheRepository;
import kr.co.deepple.feed.domain.FeedAudience;
import kr.co.deepple.feed.domain.FeedTargetGender;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class HomeFeedListLoader {

  static final String LOCK_KEY = "feed:home";

  private final HomeFeedCacheRepository homeFeedCacheRepository;
  private final FeedRepository feedRepository;
  private final DistributedLockTemplate distributedLockTemplate;

  public void loadIfNotLoaded(FeedAudience audience) {
    if (homeFeedCacheRepository.isLoaded(audience)) {
      return;
    }
    distributedLockTemplate.execute(LOCK_KEY, () -> loadIfStillNotLoaded(audience));
  }

  private void loadIfStillNotLoaded(FeedAudience audience) {
    if (homeFeedCacheRepository.isLoaded(audience)) {
      return;
    }
    homeFeedCacheRepository.replace(audience, findSortKeys(audience));
  }

  private List<HomeFeedSortKey> findSortKeys(FeedAudience audience) {
    return Stream.concat(
            feedRepository.findHomeUserFeedSortKeys(audience.grade()).stream(),
            feedRepository
                .findHomeOfficialFeedSortKeys(FeedTargetGender.visibleTo(audience.gender()))
                .stream())
        .toList();
  }
}
