package kr.co.deepple.feed.application.port.out;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import kr.co.deepple.feed.application.dto.HomeFeedSortKey;
import kr.co.deepple.feed.domain.FeedAudience;

public interface HomeFeedCacheRepository {

  int MAX_FEED_COUNT = 2_000;

  boolean isLoaded(FeedAudience audience);

  boolean expiresWithin(FeedAudience audience, Duration duration);

  List<HomeFeedSortKey> findSortKeys(FeedAudience audience, long maxScore, int count);

  void replace(FeedAudience audience, List<HomeFeedSortKey> sortKeys);

  void add(FeedAudience audience, HomeFeedSortKey sortKey);

  void remove(FeedAudience audience, long feedId);

  void removeAll(FeedAudience audience, Collection<Long> feedIds);
}
