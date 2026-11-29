package kr.co.deepple.profile.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.co.deepple.common.support.IntegrationTestSupport;
import kr.co.deepple.community.application.port.out.ProfileExchangeRepository;
import kr.co.deepple.community.domain.ProfileExchangeStatus;
import kr.co.deepple.community.fixture.ProfileExchangeFixture;
import kr.co.deepple.match.application.port.out.MatchRepository;
import kr.co.deepple.match.domain.MatchStatus;
import kr.co.deepple.match.fixture.MatchFixture;
import kr.co.deepple.member.application.port.out.spi.ProfilePhotoVisibilityPolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("프로필 사진 공개 규칙 통합 테스트")
class ProfilePhotoVisibilityServiceIntegrationTest extends IntegrationTestSupport {

  private static final long VIEWER = 1L;

  @Autowired private ProfilePhotoVisibilityService profilePhotoVisibilityService;

  @Autowired private ProfilePhotoVisibilityPolicy profilePhotoVisibilityPolicy;

  @Autowired private MatchRepository matchRepository;

  @Autowired private ProfileExchangeRepository profileExchangeRepository;

  @Test
  @DisplayName("나, 매칭 성사(방향 무관), 프로필 교환 수락(방향 무관) 상대만 사진을 볼 수 있다.")
  void visibleOnlyForSelfMatchedAndApprovedExchange() {
    // given
    match(VIEWER, 2L, MatchStatus.MATCHED);
    match(3L, VIEWER, MatchStatus.MATCHED);
    exchange(VIEWER, 4L, ProfileExchangeStatus.APPROVE);
    exchange(5L, VIEWER, ProfileExchangeStatus.APPROVE);
    match(VIEWER, 6L, MatchStatus.WAITING);
    match(7L, VIEWER, MatchStatus.REJECTED);
    match(VIEWER, 8L, MatchStatus.EXPIRED);
    exchange(VIEWER, 9L, ProfileExchangeStatus.WAITING);
    exchange(10L, VIEWER, ProfileExchangeStatus.REJECTED);
    match(12L, 13L, MatchStatus.MATCHED);
    exchange(12L, 14L, ProfileExchangeStatus.APPROVE);

    // when
    var visibleIds =
        profilePhotoVisibilityService.findPhotoVisibleIds(
            VIEWER, List.of(VIEWER, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L, 12L, 13L, 14L));

    // then
    assertThat(visibleIds).containsExactlyInAnyOrder(VIEWER, 2L, 3L, 4L, 5L);
  }

  @Test
  @DisplayName("매칭 성사와 교환 수락이 함께 있어도 한 번만 담고, 대상이 비어 있으면 빈 결과를 준다.")
  void deduplicateAndHandleEmptyTargets() {
    // given
    match(VIEWER, 2L, MatchStatus.MATCHED);
    exchange(2L, VIEWER, ProfileExchangeStatus.APPROVE);

    // when & then
    assertThat(profilePhotoVisibilityService.findPhotoVisibleIds(VIEWER, List.of(2L)))
        .containsExactly(2L);
    assertThat(profilePhotoVisibilityService.findPhotoVisibleIds(VIEWER, List.of())).isEmpty();
  }

  @Test
  @DisplayName("다른 모듈이 쓰는 member SPI도 같은 규칙을 따른다.")
  void spiFollowsSameRule() {
    // given
    exchange(VIEWER, 4L, ProfileExchangeStatus.APPROVE);

    // when & then
    assertThat(profilePhotoVisibilityPolicy.isPhotoVisible(VIEWER, 4L)).isTrue();
    assertThat(profilePhotoVisibilityPolicy.isPhotoVisible(VIEWER, 5L)).isFalse();
    assertThat(profilePhotoVisibilityPolicy.isPhotoVisible(VIEWER, VIEWER)).isTrue();
  }

  private void match(long requesterId, long responderId, MatchStatus status) {
    matchRepository.save(
        MatchFixture.builder()
            .requesterId(requesterId)
            .responderId(responderId)
            .status(status)
            .build());
  }

  private void exchange(long requesterId, long responderId, ProfileExchangeStatus status) {
    profileExchangeRepository.save(
        ProfileExchangeFixture.builder()
            .requesterId(requesterId)
            .responderId(responderId)
            .status(status)
            .build());
  }
}
