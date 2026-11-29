package kr.co.deepple.feed.application.port.out;

import java.util.Collection;
import java.util.List;
import kr.co.deepple.feed.application.dto.HomeFeedSortKey;
import kr.co.deepple.feed.domain.FeedAudience;

public interface HomeFeedCacheRepository {

  boolean isLoaded(FeedAudience audience);

  List<HomeFeedSortKey> findSortKeys(FeedAudience audience, long maxScore, int count);

  void replace(FeedAudience audience, List<HomeFeedSortKey> sortKeys);

  void add(FeedAudience audience, HomeFeedSortKey sortKey);

  void remove(FeedAudience audience, long feedId);

  void remove(long feedId);

  void removeAll(Collection<Long> feedIds);
}
