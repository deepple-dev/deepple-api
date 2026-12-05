package kr.co.deepple.feed.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.stream.LongStream;
import kr.co.deepple.common.support.IntegrationTestSupport;
import kr.co.deepple.feed.application.dto.HomeFeedSortKey;
import kr.co.deepple.feed.application.port.out.HomeFeedCacheRepository;
import kr.co.deepple.feed.domain.FeedAudience;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

@DisplayName("홈 목록 캐시 저장소 통합 테스트")
class HomeFeedCacheRepositoryImplIntegrationTest extends IntegrationTestSupport {

  private static final FeedAudience GOLD_FEMALE = new FeedAudience("GOLD", "FEMALE");
  private static final String GOLD_FEMALE_KEY = "feed:home:v3:{GOLD:FEMALE}";

  @Autowired private HomeFeedCacheRepository homeFeedCacheRepository;

  @Autowired private StringRedisTemplate redisTemplate;

  @Test
  @DisplayName("채워지지 않은 목록에는 피드를 추가하지 않는다")
  void skipAddToUnloadedList() {
    // when
    homeFeedCacheRepository.add(GOLD_FEMALE, new HomeFeedSortKey(1L, 100L));

    // then
    assertThat(homeFeedCacheRepository.findSortKeys(GOLD_FEMALE, Long.MAX_VALUE, 10)).isEmpty();
  }

  @Test
  @DisplayName("채워진 목록에는 피드를 추가한다")
  void addToLoadedList() {
    // given
    homeFeedCacheRepository.replace(GOLD_FEMALE, List.of());

    // when
    homeFeedCacheRepository.add(GOLD_FEMALE, new HomeFeedSortKey(1L, 100L));

    // then
    assertThat(homeFeedCacheRepository.findSortKeys(GOLD_FEMALE, Long.MAX_VALUE, 10))
        .containsExactly(new HomeFeedSortKey(1L, 100L));
  }

  @Test
  @DisplayName("채워졌다는 표시 없이 남은 목록을 다시 채우면 덮어쓰고 만료 시간을 건다")
  void replaceUnloadedList() {
    // given
    redisTemplate.opsForZSet().add(GOLD_FEMALE_KEY, "%019d".formatted(1L), 100);

    // when
    homeFeedCacheRepository.replace(GOLD_FEMALE, List.of(new HomeFeedSortKey(2L, 200L)));

    // then
    assertThat(homeFeedCacheRepository.isLoaded(GOLD_FEMALE)).isTrue();
    assertThat(homeFeedCacheRepository.findSortKeys(GOLD_FEMALE, Long.MAX_VALUE, 10))
        .containsExactly(new HomeFeedSortKey(2L, 200L));
    assertThat(redisTemplate.getExpire(GOLD_FEMALE_KEY)).isPositive();
  }

  @Test
  @DisplayName("남은 만료 시간이 기준 이하이면 곧 만료된다고 본다")
  void expiresWithinDuration() {
    // given
    homeFeedCacheRepository.replace(GOLD_FEMALE, List.of());
    redisTemplate.expire(GOLD_FEMALE_KEY, Duration.ofMinutes(1L));

    // when & then
    assertThat(homeFeedCacheRepository.expiresWithin(GOLD_FEMALE, Duration.ofMinutes(5L))).isTrue();
  }

  @Test
  @DisplayName("남은 만료 시간이 기준보다 길면 곧 만료되지 않는다고 본다")
  void notExpiresWithinDuration() {
    // given
    homeFeedCacheRepository.replace(GOLD_FEMALE, List.of());

    // when & then
    assertThat(homeFeedCacheRepository.expiresWithin(GOLD_FEMALE, Duration.ofMinutes(5L)))
        .isFalse();
  }

  @Test
  @DisplayName("목록이 없으면 곧 만료된다고 보지 않는다")
  void notExpiresWithinWhenMissing() {
    // when & then
    assertThat(homeFeedCacheRepository.expiresWithin(GOLD_FEMALE, Duration.ofMinutes(5L)))
        .isFalse();
  }

  @Test
  @DisplayName("만료 시간이 없는 목록은 곧 만료된다고 보고 다시 채우게 한다")
  void expiresWithinWhenNoExpire() {
    // given
    homeFeedCacheRepository.replace(GOLD_FEMALE, List.of());
    redisTemplate.persist(GOLD_FEMALE_KEY);

    // when & then
    assertThat(homeFeedCacheRepository.expiresWithin(GOLD_FEMALE, Duration.ofMinutes(5L))).isTrue();
  }

  @Test
  @DisplayName("피드를 추가해 정해진 개수를 넘으면 가장 오래된 피드를 지우고 채워졌다는 표시는 남긴다")
  void trimOldestFeedOnAdd() {
    // given
    int maxFeedCount = HomeFeedCacheRepository.MAX_FEED_COUNT;
    homeFeedCacheRepository.replace(
        GOLD_FEMALE,
        LongStream.rangeClosed(1L, maxFeedCount)
            .mapToObj(id -> new HomeFeedSortKey(id, id * 10L))
            .toList());
    HomeFeedSortKey newest = new HomeFeedSortKey(maxFeedCount + 1L, (maxFeedCount + 1L) * 10L);

    // when
    homeFeedCacheRepository.add(GOLD_FEMALE, newest);

    // then
    assertThat(homeFeedCacheRepository.isLoaded(GOLD_FEMALE)).isTrue();
    assertThat(homeFeedCacheRepository.findSortKeys(GOLD_FEMALE, Long.MAX_VALUE, 1))
        .containsExactly(newest);
    assertThat(homeFeedCacheRepository.findSortKeys(GOLD_FEMALE, 10L, 10)).isEmpty();
    assertThat(redisTemplate.opsForZSet().zCard(GOLD_FEMALE_KEY)).isEqualTo(maxFeedCount + 1L);
  }

  @Test
  @DisplayName("개수만큼 찬 목록에서 피드가 빠져도 잘린 경계보다 오래된 피드는 추가하지 않는다")
  void skipFeedOlderThanCutoff() {
    // given
    int maxFeedCount = HomeFeedCacheRepository.MAX_FEED_COUNT;
    homeFeedCacheRepository.replace(
        GOLD_FEMALE,
        LongStream.rangeClosed(1L, maxFeedCount)
            .mapToObj(id -> new HomeFeedSortKey(id, id * 10L))
            .toList());
    homeFeedCacheRepository.remove(GOLD_FEMALE, maxFeedCount);

    // when
    homeFeedCacheRepository.add(GOLD_FEMALE, new HomeFeedSortKey(maxFeedCount + 1L, 5L));

    // then
    assertThat(homeFeedCacheRepository.findSortKeys(GOLD_FEMALE, 9L, 10)).isEmpty();
    assertThat(homeFeedCacheRepository.isLoaded(GOLD_FEMALE)).isTrue();
  }

  @Test
  @DisplayName("오래된 피드를 잘라내면 잘린 경계도 함께 옮긴다")
  void moveCutoffOnTrim() {
    // given
    int maxFeedCount = HomeFeedCacheRepository.MAX_FEED_COUNT;
    homeFeedCacheRepository.replace(
        GOLD_FEMALE,
        LongStream.rangeClosed(1L, maxFeedCount)
            .mapToObj(id -> new HomeFeedSortKey(id, id * 10L))
            .toList());
    homeFeedCacheRepository.add(
        GOLD_FEMALE, new HomeFeedSortKey(maxFeedCount + 1L, (maxFeedCount + 1L) * 10L));
    homeFeedCacheRepository.remove(GOLD_FEMALE, maxFeedCount + 1L);

    // when
    homeFeedCacheRepository.add(GOLD_FEMALE, new HomeFeedSortKey(maxFeedCount + 2L, 15L));

    // then
    assertThat(homeFeedCacheRepository.findSortKeys(GOLD_FEMALE, 19L, 10)).isEmpty();
  }

  @Test
  @DisplayName("개수보다 적게 채운 목록에는 오래된 피드도 추가한다")
  void addOldFeedToUncappedList() {
    // given
    homeFeedCacheRepository.replace(GOLD_FEMALE, List.of(new HomeFeedSortKey(2L, 200L)));

    // when
    homeFeedCacheRepository.add(GOLD_FEMALE, new HomeFeedSortKey(1L, 100L));

    // then
    assertThat(homeFeedCacheRepository.findSortKeys(GOLD_FEMALE, Long.MAX_VALUE, 10))
        .containsExactly(new HomeFeedSortKey(2L, 200L), new HomeFeedSortKey(1L, 100L));
  }
}
