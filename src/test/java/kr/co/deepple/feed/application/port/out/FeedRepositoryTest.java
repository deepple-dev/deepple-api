package kr.co.deepple.feed.application.port.out;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import kr.co.deepple.common.support.RepositoryTestSupport;
import kr.co.deepple.feed.application.dto.HomeFeedSortKey;
import kr.co.deepple.feed.domain.Feed;
import kr.co.deepple.feed.domain.FeedAuthor;
import kr.co.deepple.feed.fixture.FeedAuthorFixture;
import kr.co.deepple.feed.fixture.TextFeedFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Limit;

class FeedRepositoryTest extends RepositoryTestSupport {

  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 12, 0);

  @Autowired private FeedRepository feedRepository;

  @Autowired private FeedAuthorRepository feedAuthorRepository;

  @Test
  @DisplayName("홈 목록용 회원 피드는 최신순으로 정해진 개수만큼만 찾는다")
  void findNewestHomeUserFeedSortKeys() {
    // given
    FeedAuthor author =
        feedAuthorRepository.save(FeedAuthorFixture.builder().activityStatus("ACTIVE").build());
    Feed oldest = saveGoldFeed(author, NOW.minusHours(2L));
    Feed newest = saveGoldFeed(author, NOW);
    Feed middle = saveGoldFeed(author, NOW.minusHours(1L));

    // when
    var sortKeys = feedRepository.findHomeUserFeedSortKeys("GOLD", Limit.of(2));

    // then
    assertThat(sortKeys)
        .extracting(HomeFeedSortKey::feedId)
        .containsExactly(newest.getId(), middle.getId())
        .doesNotContain(oldest.getId());
  }

  private Feed saveGoldFeed(FeedAuthor author, LocalDateTime publishedAt) {
    return feedRepository.save(
        TextFeedFixture.builder()
            .authorId(author.getId())
            .grade("GOLD")
            .publishedAt(publishedAt)
            .build());
  }
}
