package kr.co.deepple.feed.application;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import kr.co.deepple.common.lock.DistributedLockTemplate;
import kr.co.deepple.feed.application.dto.HomeFeedSortKey;
import kr.co.deepple.feed.application.port.in.SyncHomeFeedCacheUseCase;
import kr.co.deepple.feed.application.port.out.FeedRepository;
import kr.co.deepple.feed.application.port.out.FeedSnapshotCacheRepository;
import kr.co.deepple.feed.application.port.out.HomeFeedCacheRepository;
import kr.co.deepple.feed.domain.Feed;
import kr.co.deepple.feed.domain.FeedAudience;
import kr.co.deepple.feed.domain.FeedAuthor;
import kr.co.deepple.feed.domain.UserFeed;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SyncHomeFeedCacheService implements SyncHomeFeedCacheUseCase {

  private final FeedRepository feedRepository;
  private final FeedAuthorReader feedAuthorReader;
  private final HomeFeedCacheRepository homeFeedCacheRepository;
  private final FeedSnapshotCacheRepository feedSnapshotCacheRepository;
  private final DistributedLockTemplate distributedLockTemplate;

  @Override
  public void addFeed(long feedId) {
    Set<FeedAudience> audiences =
        findPublishedFeed(feedId).map(Feed::getVisibleAudiences).orElse(Set.of());
    executeForEach(
        audiences,
        audience ->
            findPublishedFeed(feedId)
                .filter(feed -> feed.getVisibleAudiences().contains(audience))
                .ifPresent(feed -> addToHome(audience, feed)));
  }

  @Override
  public void syncFeed(long feedId) {
    feedSnapshotCacheRepository.invalidateFeed(feedId);
    executeForEach(FeedAudience.ALL, audience -> syncHomeFeed(audience, feedId));
  }

  private void syncHomeFeed(FeedAudience audience, long feedId) {
    Optional<Feed> visible =
        findPublishedFeed(feedId).filter(feed -> feed.getVisibleAudiences().contains(audience));
    if (visible.isPresent()) {
      addToHome(audience, visible.get());
      return;
    }
    homeFeedCacheRepository.remove(audience, feedId);
  }

  @Override
  public void removeFeed(long feedId) {
    FeedAudience.ALL.forEach(audience ->
        distributedLockTemplate.execute(
            HomeFeedListLoader.lockKey(audience),
            HomeFeedListLoader.LOCK_WAIT,
            () -> homeFeedCacheRepository.remove(audience, feedId)));
    feedSnapshotCacheRepository.invalidateFeed(feedId);
  }

  @Override
  public void evictAuthor(long authorId) {
    feedSnapshotCacheRepository.invalidateAuthor(authorId);
  }

  @Override
  public void syncAuthorFeeds(long authorId) {
    feedSnapshotCacheRepository.invalidateAuthor(authorId);
    executeForEach(FeedAudience.ALL, audience -> syncHomeFeeds(audience, authorId));
  }

  private void syncHomeFeeds(FeedAudience audience, long authorId) {
    FeedAuthor author = feedAuthorReader.getAuthor(authorId);
    List<UserFeed> feeds = feedRepository.findPublishedUserFeedsByAuthorId(authorId);
    if (author.isActive()) {
      feeds.stream()
          .filter(feed -> feed.getVisibleAudiences().contains(audience))
          .forEach(feed -> addToHome(audience, feed));
      return;
    }
    homeFeedCacheRepository.removeAll(audience, feeds.stream().map(Feed::getId).toList());
  }

  private Optional<Feed> findPublishedFeed(long feedId) {
    return feedRepository.findByIdAndDeletedAtIsNull(feedId).filter(Feed::isPublished);
  }

  private void addToHome(FeedAudience audience, Feed feed) {
    homeFeedCacheRepository.add(audience, HomeFeedSortKey.of(feed));
  }

  private void executeForEach(Collection<FeedAudience> audiences, Consumer<FeedAudience> action) {
    audiences.forEach(audience ->
        distributedLockTemplate.executeInTransaction(
            HomeFeedListLoader.lockKey(audience),
            HomeFeedListLoader.LOCK_WAIT,
            () -> action.accept(audience)));
  }
}
