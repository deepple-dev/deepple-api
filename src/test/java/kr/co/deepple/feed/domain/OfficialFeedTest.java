package kr.co.deepple.feed.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;
import kr.co.deepple.common.exception.DeeppleException;
import kr.co.deepple.feed.fixture.OfficialFeedFixture;
import kr.co.deepple.feed.fixture.TextFeedFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@DisplayName("관리자 피드 규칙 테스트")
class OfficialFeedTest {

  @Test
  @DisplayName("공개 여부에 따라 공개 또는 숨김 상태로 만든다")
  void statusByPublished() {
    assertThat(OfficialFeedFixture.builder().isPublished(true).build().getStatus())
        .isEqualTo(FeedStatus.PUBLISHED);
    assertThat(OfficialFeedFixture.builder().isPublished(false).build().getStatus())
        .isEqualTo(FeedStatus.HIDDEN);
  }

  @Test
  @DisplayName("공개 대상이 전체면 모든 성별에, 남자·여자면 그 성별에만 등급과 관계없이 보인다")
  void visibleToTargetGender() {
    OfficialFeed all = OfficialFeedFixture.builder().build();
    OfficialFeed femaleOnly =
        OfficialFeedFixture.builder().targetGender(FeedTargetGender.FEMALE).build();

    assertThat(all.isVisibleTo("SILVER", "MALE")).isTrue();
    assertThat(all.isVisibleTo("DIAMOND", "FEMALE")).isTrue();
    assertThat(femaleOnly.isVisibleTo("SILVER", "FEMALE")).isTrue();
    assertThat(femaleOnly.isVisibleTo("GOLD", "MALE")).isFalse();
  }

  @Test
  @DisplayName("성별을 모르는 조회자에게는 전체 공개 관리자 피드만 보인다")
  void visibleToViewerWithoutGender() {
    assertThat(OfficialFeedFixture.builder().build().isVisibleTo("GOLD", null)).isTrue();
    assertThat(
            OfficialFeedFixture.builder()
                .targetGender(FeedTargetGender.MALE)
                .build()
                .isVisibleTo("GOLD", null))
        .isFalse();
  }

  @Test
  @DisplayName("등급이 없는 조회자에게는 사용자 피드도 관리자 피드도 보이지 않는다")
  void invisibleToViewerWithoutGrade() {
    assertThat(OfficialFeedFixture.builder().build().isVisibleTo(null, "MALE")).isFalse();
    assertThat(TextFeedFixture.builder().grade("GOLD").build().isVisibleTo(null, "MALE")).isFalse();
  }

  @Test
  @DisplayName("홈 피드 목록은 모든 등급에 공개 대상 성별을 곱한 것이다")
  void visibleAudiences() {
    assertThat(OfficialFeedFixture.builder().build().getVisibleAudiences())
        .isEqualTo(FeedAudience.ALL);
    assertThat(
            OfficialFeedFixture.builder()
                .targetGender(FeedTargetGender.MALE)
                .build()
                .getVisibleAudiences())
        .containsExactlyInAnyOrder(
            new FeedAudience("DIAMOND", "MALE"),
            new FeedAudience("GOLD", "MALE"),
            new FeedAudience("SILVER", "MALE"));
  }

  @Test
  @DisplayName("사용자 피드는 성별과 관계없이 같은 등급에만 보인다")
  void userFeedVisibleToSameGrade() {
    TextFeed feed = TextFeedFixture.builder().grade("GOLD").build();

    assertThat(feed.isVisibleTo("GOLD", "MALE")).isTrue();
    assertThat(feed.isVisibleTo("GOLD", "FEMALE")).isTrue();
    assertThat(feed.isVisibleTo("SILVER", "MALE")).isFalse();
    assertThat(feed.getVisibleAudiences())
        .containsExactlyInAnyOrder(
            new FeedAudience("GOLD", "MALE"), new FeedAudience("GOLD", "FEMALE"));
  }

  @Test
  @DisplayName("제목 50자, 내용 200자를 넘거나 이미지가 1~5장이 아니면 거절한다")
  void validateLimits() {
    assertErrorCode(
        OfficialFeedFixture.builder().title("가".repeat(51)), FeedErrorCode.INVALID_FEED_CONTENT);
    assertErrorCode(OfficialFeedFixture.builder().title(" "), FeedErrorCode.INVALID_FEED_CONTENT);
    assertErrorCode(
        OfficialFeedFixture.builder().content("가".repeat(201)), FeedErrorCode.INVALID_FEED_CONTENT);
    assertErrorCode(
        OfficialFeedFixture.builder().images(images(6)), FeedErrorCode.INVALID_FEED_IMAGES);
    assertErrorCode(
        OfficialFeedFixture.builder().images(List.of()), FeedErrorCode.INVALID_FEED_IMAGES);
  }

  @Test
  @DisplayName("공개 대상 성별을 바꾼다")
  void changeTargetGender() {
    OfficialFeed feed = OfficialFeedFixture.builder().build();

    feed.changeTargetGender(FeedTargetGender.FEMALE);

    assertThat(feed.getTargetGender()).isEqualTo(FeedTargetGender.FEMALE);
  }

  @Test
  @DisplayName("공개와 숨김 사이로만 바꿀 수 있고, 다시 공개해도 처음 공개 시각을 유지한다")
  void changeStatusBetweenPublishedAndHidden() {
    LocalDateTime publishedAt = LocalDateTime.of(2026, 11, 1, 9, 0);
    OfficialFeed feed = OfficialFeedFixture.builder().publishedAt(publishedAt).build();

    feed.changeStatus(FeedStatus.HIDDEN);
    feed.changeStatus(FeedStatus.PUBLISHED);

    assertThat(feed.getStatus()).isEqualTo(FeedStatus.PUBLISHED);
    assertThat(feed.getPublishedAt()).isEqualTo(publishedAt);
  }

  @Test
  @DisplayName("숨긴 채 등록한 피드는 처음 공개할 때 공개 시각이 생긴다")
  void setPublishedAtOnFirstPublish() {
    OfficialFeed feed = OfficialFeedFixture.builder().isPublished(false).build();
    assertThat(feed.getPublishedAt()).isNull();

    feed.changeStatus(FeedStatus.PUBLISHED);

    assertThat(feed.getPublishedAt()).isNotNull();
  }

  @ParameterizedTest
  @EnumSource(
      value = FeedStatus.class,
      names = {"PENDING", "REJECTED", "HIDDEN_BY_REPORT"})
  @DisplayName("공개·숨김이 아닌 상태로는 바꿀 수 없다")
  void rejectOtherStatus(FeedStatus status) {
    OfficialFeed feed = OfficialFeedFixture.builder().build();

    assertThatThrownBy(() -> feed.changeStatus(status))
        .isInstanceOf(DeeppleException.class)
        .extracting("errorCode")
        .isEqualTo(FeedErrorCode.INVALID_FEED_STATUS_CHANGE);
  }

  @Test
  @DisplayName("이미지는 보낸 순서대로 바꾼다")
  void changeImagesInRequestOrder() {
    List<FeedImage> current = images(3);
    OfficialFeed feed = OfficialFeedFixture.builder().images(current).build();
    FeedImage added = FeedImage.of(10L, "key10", "thumb10", 0);

    feed.changeImages(List.of(added, current.get(2), current.get(0)));

    assertThat(feed.getImageIds()).containsExactly(10L, 2L, 0L);
  }

  @Test
  @DisplayName("이미지를 모두 지우거나 5장을 넘게 바꿀 수 없다")
  void rejectInvalidImageChange() {
    OfficialFeed feed = OfficialFeedFixture.builder().build();

    assertThatThrownBy(() -> feed.changeImages(List.of()))
        .isInstanceOf(DeeppleException.class)
        .extracting("errorCode")
        .isEqualTo(FeedErrorCode.INVALID_FEED_IMAGES);
    assertThatThrownBy(() -> feed.changeImages(images(6)))
        .isInstanceOf(DeeppleException.class)
        .extracting("errorCode")
        .isEqualTo(FeedErrorCode.INVALID_FEED_IMAGES);
  }

  private static List<FeedImage> images(int count) {
    return IntStream.range(0, count)
        .mapToObj(index -> FeedImage.of((long) index, "key" + index, "thumb" + index, index))
        .toList();
  }

  private static void assertErrorCode(OfficialFeedFixture fixture, FeedErrorCode errorCode) {
    assertThatThrownBy(fixture::build)
        .isInstanceOf(DeeppleException.class)
        .extracting("errorCode")
        .isEqualTo(errorCode);
  }
}
