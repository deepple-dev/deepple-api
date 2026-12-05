package kr.co.deepple.feed.application;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import kr.co.deepple.common.lock.DistributedLockTemplate;
import kr.co.deepple.feed.application.dto.HomeFeedSortKey;
import kr.co.deepple.feed.application.port.out.FeedRepository;
import kr.co.deepple.feed.application.port.out.HomeFeedCacheRepository;
import kr.co.deepple.feed.domain.FeedAudience;
import kr.co.deepple.feed.domain.FeedTargetGender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class HomeFeedListLoader {

  private static final String LOCK_KEY_PREFIX = "feed:home:";
  static final Duration LOCK_WAIT = Duration.ofSeconds(10L);
  private static final Duration REFRESH_BEFORE_EXPIRY = Duration.ofMinutes(5L);
  private static final Comparator<HomeFeedSortKey> NEWEST_FIRST =
      Comparator.comparingLong(HomeFeedSortKey::score)
          .thenComparingLong(HomeFeedSortKey::feedId)
          .reversed();

  private final HomeFeedCacheRepository homeFeedCacheRepository;
  private final FeedRepository feedRepository;
  private final DistributedLockTemplate distributedLockTemplate;

  static String lockKey(FeedAudience audience) {
    return LOCK_KEY_PREFIX + audience.grade() + ":" + audience.gender();
  }

  public void loadIfNeeded(FeedAudience audience) {
    if (!homeFeedCacheRepository.isLoaded(audience)) {
      distributedLockTemplate.execute(
          lockKey(audience), LOCK_WAIT, () -> loadIfStillNotLoaded(audience));
      return;
    }
    if (homeFeedCacheRepository.expiresWithin(audience, REFRESH_BEFORE_EXPIRY)) {
      refreshQuietly(audience);
    }
  }

  private void loadIfStillNotLoaded(FeedAudience audience) {
    if (homeFeedCacheRepository.isLoaded(audience)) {
      return;
    }
    homeFeedCacheRepository.replace(audience, findSortKeys(audience));
  }

  private void refreshQuietly(FeedAudience audience) {
    try {
      distributedLockTemplate.executeIfAvailable(
          lockKey(audience), () -> refreshIfStillExpiring(audience));
    } catch (RuntimeException e) {
      log.atWarn()
          .addKeyValue("grade", audience.grade())
          .addKeyValue("gender", audience.gender())
          .setCause(e)
          .log("홈 목록 미리 갱신 실패");
    }
  }

  private void refreshIfStillExpiring(FeedAudience audience) {
    if (homeFeedCacheRepository.isLoaded(audience)
        && !homeFeedCacheRepository.expiresWithin(audience, REFRESH_BEFORE_EXPIRY)) {
      return;
    }
    homeFeedCacheRepository.replace(audience, findSortKeys(audience));
  }

  private List<HomeFeedSortKey> findSortKeys(FeedAudience audience) {
    Limit limit = Limit.of(HomeFeedCacheRepository.MAX_FEED_COUNT);
    return Stream.concat(
            feedRepository.findHomeUserFeedSortKeys(audience.grade(), limit).stream(),
            feedRepository
                .findHomeOfficialFeedSortKeys(FeedTargetGender.visibleTo(audience.gender()), limit)
                .stream())
        .sorted(NEWEST_FIRST)
        .limit(HomeFeedCacheRepository.MAX_FEED_COUNT)
        .toList();
  }
}
