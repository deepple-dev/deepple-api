package kr.co.deepple.feed.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import kr.co.deepple.common.lock.DistributedLockTemplate;
import kr.co.deepple.common.support.IntegrationTestSupport;
import kr.co.deepple.feed.application.dto.HomeFeedSortKey;
import kr.co.deepple.feed.application.port.out.FeedAuthorRepository;
import kr.co.deepple.feed.application.port.out.FeedRepository;
import kr.co.deepple.feed.application.port.out.HomeFeedCacheRepository;
import kr.co.deepple.feed.domain.Feed;
import kr.co.deepple.feed.domain.FeedAudience;
import kr.co.deepple.feed.domain.FeedAuthor;
import kr.co.deepple.feed.fixture.FeedAuthorFixture;
import kr.co.deepple.feed.fixture.TextFeedFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@DisplayName("홈 목록 다시 채우기 통합 테스트")
class HomeFeedListLoaderIntegrationTest extends IntegrationTestSupport {

  private static final FeedAudience GOLD_MALE = new FeedAudience("GOLD", "MALE");
  private static final FeedAudience SILVER_FEMALE = new FeedAudience("SILVER", "FEMALE");
  private static final String GOLD_MALE_KEY = "feed:home:v3:{GOLD:MALE}";

  private static final int REQUEST_COUNT = 10;
  private static final long ADD_WAIT_MILLIS = 500L;
  private static final long LATCH_WAIT_SECONDS = 10L;
  private static final long SLOW_LOAD_MILLIS = 4000L;
  private static final Duration REFRESH_BEFORE_EXPIRY = Duration.ofMinutes(5L);

  @Autowired private HomeFeedListLoader homeFeedListLoader;

  @Autowired private HomeFeedCacheRepository homeFeedCacheRepository;

  @Autowired private SyncHomeFeedCacheService syncHomeFeedCacheService;

  @Autowired private FeedAuthorRepository feedAuthorRepository;

  @Autowired private DistributedLockTemplate distributedLockTemplate;

  @Autowired private StringRedisTemplate redisTemplate;

  @MockitoSpyBean private FeedRepository feedRepository;

  @Test
  @DisplayName("목록이 빈 등급에 요청이 한꺼번에 와도 DB에서 한 번만 채우고, 피드가 없어도 빈 목록을 남긴다")
  void loadOnlyOnceForConcurrentRequests() throws Exception {
    // given
    CountDownLatch ready = new CountDownLatch(1);
    try (ExecutorService executor = Executors.newFixedThreadPool(REQUEST_COUNT)) {
      List<CompletableFuture<Void>> futures =
          IntStream.range(0, REQUEST_COUNT)
              .mapToObj(index ->
                  CompletableFuture.runAsync(
                      () -> {
                        await(ready);
                        homeFeedListLoader.loadIfNeeded(GOLD_MALE);
                      },
                      executor))
              .toList();

      // when
      ready.countDown();
      CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
    }

    // then
    verify(feedRepository, times(1)).findHomeUserFeedSortKeys(eq("GOLD"), any());
    assertThat(homeFeedCacheRepository.isLoaded(GOLD_MALE)).isTrue();
    assertThat(homeFeedCacheRepository.findSortKeys(GOLD_MALE, Long.MAX_VALUE, 10)).isEmpty();
  }

  @Test
  @DisplayName("목록을 DB에서 읽은 뒤 발행된 피드도 다시 채운 목록에 남는다")
  void keepFeedPublishedWhileLoading() {
    // given
    Feed feed = feedRepository.save(TextFeedFixture.builder().grade("GOLD").build());
    AtomicReference<CompletableFuture<Void>> adding = new AtomicReference<>();
    try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
      doAnswer(
              invocation -> {
                adding.set(
                    CompletableFuture.runAsync(
                        () -> syncHomeFeedCacheService.addFeed(feed.getId()), executor));
                adding
                    .get()
                    .exceptionally(e -> null)
                    .completeOnTimeout(null, ADD_WAIT_MILLIS, TimeUnit.MILLISECONDS)
                    .join();
                return List.of();
              })
          .when(feedRepository)
          .findHomeUserFeedSortKeys(eq("GOLD"), any());

      // when
      homeFeedListLoader.loadIfNeeded(GOLD_MALE);
    }

    // then
    adding.get().join();
    assertThat(homeFeedCacheRepository.findSortKeys(GOLD_MALE, Long.MAX_VALUE, 10))
        .extracting(HomeFeedSortKey::feedId)
        .containsExactly(feed.getId());
  }

  @Test
  @DisplayName("목록이 채워지지 않은 사이 발행된 피드도 목록을 채울 때 함께 채운다")
  void loadFeedPublishedWhileUnloaded() {
    // given
    FeedAuthor author =
        feedAuthorRepository.save(FeedAuthorFixture.builder().activityStatus("ACTIVE").build());
    Feed feed =
        feedRepository.save(
            TextFeedFixture.builder().authorId(author.getId()).grade("GOLD").build());
    syncHomeFeedCacheService.addFeed(feed.getId());

    // when
    homeFeedListLoader.loadIfNeeded(GOLD_MALE);

    // then
    assertThat(homeFeedCacheRepository.isLoaded(GOLD_MALE)).isTrue();
    assertThat(homeFeedCacheRepository.findSortKeys(GOLD_MALE, Long.MAX_VALUE, 10))
        .extracting(HomeFeedSortKey::feedId)
        .containsExactly(feed.getId());
  }

  @Test
  @DisplayName("한 등급·성별 목록을 채우는 동안에도 다른 등급·성별 목록은 기다리지 않고 채운다")
  void loadOtherAudienceWhileLoading() {
    // given
    CountDownLatch release = new CountDownLatch(1);
    try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
      CompletableFuture<Void> goldMaleLoading = loadGoldMaleUntil(release, executor);
      try {
        // when
        homeFeedListLoader.loadIfNeeded(SILVER_FEMALE);

        // then
        assertThat(homeFeedCacheRepository.isLoaded(SILVER_FEMALE)).isTrue();
        assertThat(homeFeedCacheRepository.isLoaded(GOLD_MALE)).isFalse();
      } finally {
        release.countDown();
      }
      goldMaleLoading.join();
    }
    assertThat(homeFeedCacheRepository.isLoaded(GOLD_MALE)).isTrue();
  }

  @Test
  @DisplayName("한 등급·성별 목록을 채우는 동안에도 다른 등급·성별에 보이는 피드는 기다리지 않고 추가한다")
  void addFeedToOtherAudienceWhileLoading() {
    // given
    FeedAuthor author =
        feedAuthorRepository.save(FeedAuthorFixture.builder().activityStatus("ACTIVE").build());
    Feed feed =
        feedRepository.save(
            TextFeedFixture.builder().authorId(author.getId()).grade("SILVER").build());
    homeFeedCacheRepository.replace(SILVER_FEMALE, List.of());
    CountDownLatch release = new CountDownLatch(1);
    try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
      CompletableFuture<Void> goldMaleLoading = loadGoldMaleUntil(release, executor);
      try {
        // when
        syncHomeFeedCacheService.addFeed(feed.getId());

        // then
        assertThat(homeFeedCacheRepository.findSortKeys(SILVER_FEMALE, Long.MAX_VALUE, 10))
            .extracting(HomeFeedSortKey::feedId)
            .containsExactly(feed.getId());
      } finally {
        release.countDown();
      }
      goldMaleLoading.join();
    }
  }

  @Test
  @DisplayName("목록을 채우는 데 3초가 넘게 걸려도 기다리던 요청은 실패하지 않고 채워진 목록을 쓴다")
  void waitForSlowLoad() {
    // given
    CountDownLatch release = new CountDownLatch(1);
    try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
      CompletableFuture<Void> goldMaleLoading = loadGoldMaleUntil(release, executor);
      CompletableFuture.runAsync(
          release::countDown,
          CompletableFuture.delayedExecutor(SLOW_LOAD_MILLIS, TimeUnit.MILLISECONDS));

      // when
      CompletableFuture<Void> waiting =
          CompletableFuture.runAsync(() -> homeFeedListLoader.loadIfNeeded(GOLD_MALE), executor);

      // then
      CompletableFuture.allOf(goldMaleLoading, waiting).join();
    }
    verify(feedRepository, times(1)).findHomeUserFeedSortKeys(eq("GOLD"), any());
    assertThat(homeFeedCacheRepository.isLoaded(GOLD_MALE)).isTrue();
  }

  @Test
  @DisplayName("목록이 곧 만료되면 만료 전에 DB에서 다시 채우고 만료 시간을 늘린다")
  void refreshBeforeExpiry() {
    // given
    homeFeedCacheRepository.replace(GOLD_MALE, List.of());
    redisTemplate.expire(GOLD_MALE_KEY, Duration.ofMinutes(1L));
    FeedAuthor author =
        feedAuthorRepository.save(FeedAuthorFixture.builder().activityStatus("ACTIVE").build());
    Feed feed =
        feedRepository.save(
            TextFeedFixture.builder().authorId(author.getId()).grade("GOLD").build());

    // when
    homeFeedListLoader.loadIfNeeded(GOLD_MALE);

    // then
    assertThat(homeFeedCacheRepository.findSortKeys(GOLD_MALE, Long.MAX_VALUE, 10))
        .extracting(HomeFeedSortKey::feedId)
        .containsExactly(feed.getId());
    assertThat(homeFeedCacheRepository.expiresWithin(GOLD_MALE, REFRESH_BEFORE_EXPIRY)).isFalse();
  }

  @Test
  @DisplayName("목록이 곧 만료되지 않으면 DB에서 다시 채우지 않는다")
  void skipRefreshWhenNotExpiring() {
    // given
    homeFeedCacheRepository.replace(GOLD_MALE, List.of());

    // when
    homeFeedListLoader.loadIfNeeded(GOLD_MALE);

    // then
    verify(feedRepository, never()).findHomeUserFeedSortKeys(anyString(), any());
  }

  @Test
  @DisplayName("곧 만료되는 목록을 다른 요청이 이미 갱신 중이면 기다리지 않고 기존 목록을 쓴다")
  void skipRefreshWhileAnotherRefreshes() {
    // given
    homeFeedCacheRepository.replace(GOLD_MALE, List.of());
    redisTemplate.expire(GOLD_MALE_KEY, Duration.ofMinutes(1L));
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
      CompletableFuture<Void> holding =
          CompletableFuture.runAsync(
              () ->
                  distributedLockTemplate.execute(
                      HomeFeedListLoader.lockKey(GOLD_MALE),
                      () -> {
                        locked.countDown();
                        await(release);
                      }),
              executor);
      await(locked);
      try {
        // when
        homeFeedListLoader.loadIfNeeded(GOLD_MALE);

        // then
        verify(feedRepository, never()).findHomeUserFeedSortKeys(anyString(), any());
        assertThat(homeFeedCacheRepository.isLoaded(GOLD_MALE)).isTrue();
      } finally {
        release.countDown();
      }
      holding.join();
    }
  }

  @Test
  @DisplayName("목록을 다시 채울 때 고정 공식 피드를 맨 앞에 두고 최신 피드를 정해진 개수만큼만 남긴다")
  void loadOnlyNewestFeeds() {
    // given
    int maxFeedCount = HomeFeedCacheRepository.MAX_FEED_COUNT;
    List<HomeFeedSortKey> userFeeds =
        LongStream.rangeClosed(1L, maxFeedCount)
            .mapToObj(id -> new HomeFeedSortKey(id, id * 10L))
            .toList();
    HomeFeedSortKey pinnedOfficialFeed = new HomeFeedSortKey(maxFeedCount + 1L, 1L << 53);
    doReturn(userFeeds).when(feedRepository).findHomeUserFeedSortKeys(eq("GOLD"), any());
    doReturn(List.of(pinnedOfficialFeed))
        .when(feedRepository)
        .findHomeOfficialFeedSortKeys(any(), any());

    // when
    homeFeedListLoader.loadIfNeeded(GOLD_MALE);

    // then
    assertThat(homeFeedCacheRepository.findSortKeys(GOLD_MALE, Long.MAX_VALUE, 2))
        .containsExactly(pinnedOfficialFeed, userFeeds.getLast());
    assertThat(homeFeedCacheRepository.findSortKeys(GOLD_MALE, 10L, 10)).isEmpty();
    assertThat(redisTemplate.opsForZSet().zCard(GOLD_MALE_KEY)).isEqualTo(maxFeedCount + 1L);
  }

  private CompletableFuture<Void> loadGoldMaleUntil(
      CountDownLatch release, ExecutorService executor) {
    CountDownLatch loading = new CountDownLatch(1);
    doAnswer(
            invocation -> {
              loading.countDown();
              await(release);
              return List.of();
            })
        .when(feedRepository)
        .findHomeUserFeedSortKeys(eq("GOLD"), any());
    CompletableFuture<Void> goldMaleLoading =
        CompletableFuture.runAsync(() -> homeFeedListLoader.loadIfNeeded(GOLD_MALE), executor);
    await(loading);
    return goldMaleLoading;
  }

  private static void await(CountDownLatch latch) {
    try {
      if (!latch.await(LATCH_WAIT_SECONDS, TimeUnit.SECONDS)) {
        throw new IllegalStateException("기다리는 작업이 시작되지 않았습니다");
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }
}
