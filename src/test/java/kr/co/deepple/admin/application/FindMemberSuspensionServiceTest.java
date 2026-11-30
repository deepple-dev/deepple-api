package kr.co.deepple.admin.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import java.time.Instant;
import java.util.Optional;
import kr.co.deepple.admin.application.port.in.MemberSuspension;
import kr.co.deepple.admin.application.port.out.SuspensionRepository;
import kr.co.deepple.admin.domain.SuspensionStatus;
import kr.co.deepple.admin.fixture.SuspensionFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FindMemberSuspensionServiceTest {

  private static final long MEMBER_ID = 1L;

  @Mock private SuspensionRepository suspensionRepository;

  @InjectMocks private FindMemberSuspensionService findMemberSuspensionService;

  @Test
  @DisplayName("일시 정지된 회원은 정지 상태와 만료 시각을 돌려준다.")
  void findTemporarySuspension() {
    Instant expireAt = Instant.parse("2026-12-03T01:00:00Z");
    given(suspensionRepository.findByMemberId(MEMBER_ID))
        .willReturn(
            Optional.of(
                SuspensionFixture.builder()
                    .memberId(MEMBER_ID)
                    .status(SuspensionStatus.TEMPORARY)
                    .expireAt(expireAt)
                    .build()));

    assertThat(findMemberSuspensionService.findMemberSuspension(MEMBER_ID))
        .contains(new MemberSuspension("TEMPORARY", expireAt));
  }

  @Test
  @DisplayName("영구 정지된 회원은 만료 시각 없이 정지 상태만 돌려준다.")
  void findPermanentSuspension() {
    given(suspensionRepository.findByMemberId(MEMBER_ID))
        .willReturn(
            Optional.of(
                SuspensionFixture.builder()
                    .memberId(MEMBER_ID)
                    .status(SuspensionStatus.PERMANENT)
                    .build()));

    assertThat(findMemberSuspensionService.findMemberSuspension(MEMBER_ID))
        .contains(new MemberSuspension("PERMANENT", null));
  }

  @Test
  @DisplayName("정지 기록이 없으면 비어 있다.")
  void findNoSuspension() {
    given(suspensionRepository.findByMemberId(MEMBER_ID)).willReturn(Optional.empty());

    assertThat(findMemberSuspensionService.findMemberSuspension(MEMBER_ID)).isEmpty();
  }
}
