package kr.co.deepple.feed.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import io.lettuce.core.cluster.SlotHash;
import java.util.List;
import kr.co.deepple.feed.application.dto.HomeFeedSortKey;
import kr.co.deepple.feed.domain.FeedAudience;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;

@ExtendWith(MockitoExtension.class)
@DisplayName("홈 목록 캐시 저장소 테스트")
class HomeFeedCacheRepositoryImplTest {

  @Mock private StringRedisTemplate redisTemplate;

  @Mock private ZSetOperations<String, String> zSetOperations;

  @InjectMocks private HomeFeedCacheRepositoryImpl homeFeedCacheRepository;

  @Test
  @DisplayName("다시 채우는 임시 목록을 목록과 같은 cluster slot에 둔다")
  void putLoadingKeyInSameSlot() {
    // given
    given(redisTemplate.opsForZSet()).willReturn(zSetOperations);

    // when
    homeFeedCacheRepository.replace(
        new FeedAudience("GOLD", "FEMALE"), List.of(new HomeFeedSortKey(1L, 100L)));

    // then
    ArgumentCaptor<String> loadingKey = ArgumentCaptor.forClass(String.class);
    ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
    verify(redisTemplate).rename(loadingKey.capture(), key.capture());
    assertThat(SlotHash.getSlot(loadingKey.getValue())).isEqualTo(SlotHash.getSlot(key.getValue()));
  }
}
