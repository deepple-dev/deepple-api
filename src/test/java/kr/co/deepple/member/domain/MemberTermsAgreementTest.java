package kr.co.deepple.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import kr.co.deepple.member.fixture.MemberTermsAgreementFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MemberTermsAgreementTest {

  private static final LocalDateTime AGREED_AT = LocalDateTime.of(2026, 11, 29, 15, 0);
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 9, 0);

  @Test
  @DisplayName("같은 버전에 다시 동의하면 처음 동의한 시각을 유지한다.")
  void keepAgreedAtWhenAgreeSameVersionAgain() {
    MemberTermsAgreement agreement =
        MemberTermsAgreementFixture.builder().version("2026-11-28").agreedAt(AGREED_AT).build();

    agreement.update("2026-11-28", true, NOW);

    assertThat(agreement.getAgreedAt()).isEqualTo(AGREED_AT);
  }

  @Test
  @DisplayName("새 버전에 동의하면 버전과 동의 시각을 바꾼다.")
  void updateVersionAndAgreedAtWhenAgreeNewVersion() {
    MemberTermsAgreement agreement =
        MemberTermsAgreementFixture.builder().version("2026-11-28").agreedAt(AGREED_AT).build();

    agreement.update("2027-01-01", true, NOW);

    assertThat(agreement.getVersion()).isEqualTo("2027-01-01");
    assertThat(agreement.getAgreedAt()).isEqualTo(NOW);
  }

  @Test
  @DisplayName("동의를 철회하면 동의 시각을 비운다.")
  void clearAgreedAtWhenDisagree() {
    MemberTermsAgreement agreement = MemberTermsAgreementFixture.builder().build();

    agreement.update("2026-11-28", false, NOW);

    assertThat(agreement.isAgreed()).isFalse();
    assertThat(agreement.getAgreedAt()).isNull();
  }

  @Test
  @DisplayName("동의하지 않은 약관에 동의하면 지금 시각을 동의 시각으로 둔다.")
  void setAgreedAtWhenAgreeAfterDisagree() {
    MemberTermsAgreement agreement =
        MemberTermsAgreementFixture.builder().agreed(false).agreedAt(null).build();

    agreement.update("2026-11-28", true, NOW);

    assertThat(agreement.isAgreed()).isTrue();
    assertThat(agreement.getAgreedAt()).isEqualTo(NOW);
  }

  @Test
  @DisplayName("철회한 뒤 같은 버전에 다시 동의하면 새 동의 시각을 둔다.")
  void setNewAgreedAtWhenAgreeSameVersionAfterDisagree() {
    MemberTermsAgreement agreement =
        MemberTermsAgreementFixture.builder().version("2026-11-28").agreedAt(AGREED_AT).build();
    agreement.update("2026-11-28", false, AGREED_AT.plusDays(1));

    agreement.update("2026-11-28", true, NOW);

    assertThat(agreement.getAgreedAt()).isEqualTo(NOW);
  }
}
