package kr.co.deepple.feed.domain;

import static org.assertj.core.api.Assertions.assertThat;

import kr.co.deepple.feed.fixture.FeedAuthorFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("홈 피드 목록 단위 테스트")
class FeedAudienceTest {

  @Test
  @DisplayName("등급과 성별이 모두 있는 회원만 홈 피드 목록을 갖는다")
  void ofViewer() {
    assertThat(FeedAudience.of(FeedAuthorFixture.builder().grade("GOLD").gender("FEMALE").build()))
        .contains(new FeedAudience("GOLD", "FEMALE"));
    assertThat(FeedAudience.of(FeedAuthorFixture.builder().grade(null).build())).isEmpty();
    assertThat(FeedAudience.of(FeedAuthorFixture.builder().grade("GOLD").gender(null).build()))
        .isEmpty();
  }

  @Test
  @DisplayName("전체 목록은 세 등급과 두 성별을 곱한 여섯 개다")
  void all() {
    assertThat(FeedAudience.ALL).hasSize(6);
  }

  @Test
  @DisplayName("보는 사람 성별에 보이는 공개 대상은 전체와 그 성별이고, 성별을 모르면 전체뿐이다")
  void visibleTargetGenders() {
    assertThat(FeedTargetGender.visibleTo("MALE"))
        .containsExactlyInAnyOrder(FeedTargetGender.ALL, FeedTargetGender.MALE);
    assertThat(FeedTargetGender.visibleTo("FEMALE"))
        .containsExactlyInAnyOrder(FeedTargetGender.ALL, FeedTargetGender.FEMALE);
    assertThat(FeedTargetGender.visibleTo(null)).containsExactly(FeedTargetGender.ALL);
  }
}
