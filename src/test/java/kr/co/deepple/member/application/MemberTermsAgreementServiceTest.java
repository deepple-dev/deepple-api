package kr.co.deepple.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import kr.co.deepple.common.exception.DeeppleException;
import kr.co.deepple.member.application.dto.TermsAgreementUpdateRequest;
import kr.co.deepple.member.application.dto.TermsAgreementView;
import kr.co.deepple.member.application.dto.TermsAgreementViews;
import kr.co.deepple.member.application.dto.TermsAgreementsUpdateRequest;
import kr.co.deepple.member.application.port.out.MemberRepository;
import kr.co.deepple.member.application.port.out.MemberTermsAgreementRepository;
import kr.co.deepple.member.domain.MemberErrorCode;
import kr.co.deepple.member.domain.MemberTermsAgreement;
import kr.co.deepple.member.domain.TermsType;
import kr.co.deepple.member.fixture.MemberFixture;
import kr.co.deepple.member.fixture.MemberTermsAgreementFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MemberTermsAgreementServiceTest {

  private static final long MEMBER_ID = 1L;
  private static final String VERSION = "2026-11-28";

  @Mock private MemberRepository memberRepository;

  @Mock private MemberTermsAgreementRepository memberTermsAgreementRepository;

  @InjectMocks private MemberTermsAgreementService memberTermsAgreementService;

  @Nested
  @DisplayName("약관 동의 저장")
  class Agree {

    @Test
    @DisplayName("기록이 없는 약관은 새로 저장한다.")
    void saveNewAgreement() {
      when(memberRepository.findByIdForUpdate(MEMBER_ID))
          .thenReturn(Optional.of(MemberFixture.builder().id(MEMBER_ID).build()));
      when(memberTermsAgreementRepository.findByMemberId(MEMBER_ID)).thenReturn(List.of());

      memberTermsAgreementService.agree(
          MEMBER_ID, request(new TermsAgreementUpdateRequest("TERMS_OF_SERVICE", VERSION, true)));

      ArgumentCaptor<MemberTermsAgreement> captor =
          ArgumentCaptor.forClass(MemberTermsAgreement.class);
      verify(memberTermsAgreementRepository).save(captor.capture());
      MemberTermsAgreement saved = captor.getValue();
      assertThat(saved.getMemberId()).isEqualTo(MEMBER_ID);
      assertThat(saved.getType()).isEqualTo(TermsType.TERMS_OF_SERVICE);
      assertThat(saved.getVersion()).isEqualTo(VERSION);
      assertThat(saved.isAgreed()).isTrue();
      assertThat(saved.getAgreedAt()).isNotNull();
    }

    @Test
    @DisplayName("기록이 있는 약관은 새로 저장하지 않고 고친다.")
    void updateExistingAgreement() {
      MemberTermsAgreement existing =
          MemberTermsAgreementFixture.builder()
              .memberId(MEMBER_ID)
              .type(TermsType.PRIVACY_POLICY)
              .version(VERSION)
              .build();
      when(memberRepository.findByIdForUpdate(MEMBER_ID))
          .thenReturn(Optional.of(MemberFixture.builder().id(MEMBER_ID).build()));
      when(memberTermsAgreementRepository.findByMemberId(MEMBER_ID)).thenReturn(List.of(existing));

      memberTermsAgreementService.agree(
          MEMBER_ID,
          request(new TermsAgreementUpdateRequest("PRIVACY_POLICY", "2027-01-01", true)));

      verify(memberTermsAgreementRepository, never()).save(any());
      assertThat(existing.getVersion()).isEqualTo("2027-01-01");
    }

    @Test
    @DisplayName("알 수 없는 약관 종류면 실패한다.")
    void failWhenUnknownType() {
      assertThatThrownBy(() ->
              memberTermsAgreementService.agree(
                  MEMBER_ID, request(new TermsAgreementUpdateRequest("MARKETING", VERSION, true))))
          .isInstanceOf(DeeppleException.class)
          .hasFieldOrPropertyWithValue("errorCode", MemberErrorCode.INVALID_TERMS_TYPE);
      verify(memberTermsAgreementRepository, never()).save(any());
    }

    @Test
    @DisplayName("같은 약관 종류를 한 번에 여러 번 보내면 실패한다.")
    void failWhenDuplicateType() {
      assertThatThrownBy(() ->
              memberTermsAgreementService.agree(
                  MEMBER_ID,
                  request(
                      new TermsAgreementUpdateRequest("TERMS_OF_SERVICE", VERSION, true),
                      new TermsAgreementUpdateRequest("TERMS_OF_SERVICE", VERSION, false))))
          .isInstanceOf(DeeppleException.class)
          .hasFieldOrPropertyWithValue("errorCode", MemberErrorCode.DUPLICATE_TERMS_TYPE);
    }

    @Test
    @DisplayName("회원이 없으면 실패한다.")
    void failWhenMemberNotFound() {
      when(memberRepository.findByIdForUpdate(MEMBER_ID)).thenReturn(Optional.empty());

      assertThatThrownBy(() ->
              memberTermsAgreementService.agree(
                  MEMBER_ID,
                  request(new TermsAgreementUpdateRequest("TERMS_OF_SERVICE", VERSION, true))))
          .isInstanceOf(DeeppleException.class)
          .hasFieldOrPropertyWithValue("errorCode", MemberErrorCode.MEMBER_NOT_FOUND);
    }
  }

  @Nested
  @DisplayName("약관 동의 조회")
  class GetAgreements {

    @Test
    @DisplayName("기록이 없으면 모든 약관을 동의하지 않은 것으로 내려 주고 필수 약관 동의 여부는 false다.")
    void respondNotAgreedWhenNoRecord() {
      when(memberTermsAgreementRepository.findByMemberId(MEMBER_ID)).thenReturn(List.of());

      TermsAgreementViews result = memberTermsAgreementService.getAgreements(MEMBER_ID);

      assertThat(result.requiredAgreed()).isFalse();
      assertThat(result.agreements())
          .extracting(TermsAgreementView::type)
          .containsExactly("TERMS_OF_SERVICE", "PRIVACY_POLICY");
      assertThat(result.agreements())
          .allSatisfy(view -> {
            assertThat(view.agreed()).isFalse();
            assertThat(view.version()).isNull();
            assertThat(view.agreedAt()).isNull();
          });
    }

    @Test
    @DisplayName("필수 약관 중 하나만 동의했으면 필수 약관 동의 여부는 false다.")
    void respondRequiredNotAgreedWhenPartiallyAgreed() {
      when(memberTermsAgreementRepository.findByMemberId(MEMBER_ID))
          .thenReturn(
              List.of(
                  MemberTermsAgreementFixture.builder()
                      .memberId(MEMBER_ID)
                      .type(TermsType.TERMS_OF_SERVICE)
                      .build()));

      TermsAgreementViews result = memberTermsAgreementService.getAgreements(MEMBER_ID);

      assertThat(result.requiredAgreed()).isFalse();
      assertThat(result.agreements().get(0).agreed()).isTrue();
      assertThat(result.agreements().get(1).agreed()).isFalse();
    }

    @Test
    @DisplayName("필수 약관에 모두 동의했으면 필수 약관 동의 여부는 true다.")
    void respondRequiredAgreedWhenAllRequiredAgreed() {
      when(memberTermsAgreementRepository.findByMemberId(MEMBER_ID))
          .thenReturn(
              List.of(
                  MemberTermsAgreementFixture.builder()
                      .memberId(MEMBER_ID)
                      .type(TermsType.TERMS_OF_SERVICE)
                      .build(),
                  MemberTermsAgreementFixture.builder()
                      .memberId(MEMBER_ID)
                      .type(TermsType.PRIVACY_POLICY)
                      .build()));

      TermsAgreementViews result = memberTermsAgreementService.getAgreements(MEMBER_ID);

      assertThat(result.requiredAgreed()).isTrue();
    }

    @Test
    @DisplayName("필수 약관 동의를 철회했으면 필수 약관 동의 여부는 false다.")
    void respondRequiredNotAgreedWhenDisagreed() {
      when(memberTermsAgreementRepository.findByMemberId(MEMBER_ID))
          .thenReturn(
              List.of(
                  MemberTermsAgreementFixture.builder()
                      .memberId(MEMBER_ID)
                      .type(TermsType.TERMS_OF_SERVICE)
                      .build(),
                  MemberTermsAgreementFixture.builder()
                      .memberId(MEMBER_ID)
                      .type(TermsType.PRIVACY_POLICY)
                      .agreed(false)
                      .build()));

      TermsAgreementViews result = memberTermsAgreementService.getAgreements(MEMBER_ID);

      assertThat(result.requiredAgreed()).isFalse();
    }
  }

  private static TermsAgreementsUpdateRequest request(TermsAgreementUpdateRequest... items) {
    return new TermsAgreementsUpdateRequest(List.of(items));
  }
}
