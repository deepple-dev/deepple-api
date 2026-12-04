package kr.co.deepple.feed.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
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
}
