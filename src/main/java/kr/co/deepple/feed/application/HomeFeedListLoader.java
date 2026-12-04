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

  private static final String LOCK_KEY_PREFIX = "feed:home:";

  private final HomeFeedCacheRepository homeFeedCacheRepository;
  private final FeedRepository feedRepository;
  private final DistributedLockTemplate distributedLockTemplate;

  static String lockKey(FeedAudience audience) {
    return LOCK_KEY_PREFIX + audience.grade() + ":" + audience.gender();
  }

  public void loadIfNotLoaded(FeedAudience audience) {
    if (homeFeedCacheRepository.isLoaded(audience)) {
      return;
    }
    distributedLockTemplate.execute(lockKey(audience), () -> loadIfStillNotLoaded(audience));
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
