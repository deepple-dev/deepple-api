package kr.co.deepple.member.fixture;

import static org.springframework.test.util.ReflectionTestUtils.setField;

import java.time.LocalDateTime;
import kr.co.deepple.member.domain.MemberTermsAgreement;
import kr.co.deepple.member.domain.TermsType;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;

@Setter
@Accessors(fluent = true, chain = true)
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class MemberTermsAgreementFixture {

  private Long id;
  private long memberId = 1L;
  private TermsType type = TermsType.TERMS_OF_SERVICE;
  private String version = "2026-11-28";
  private boolean agreed = true;
  private LocalDateTime agreedAt = LocalDateTime.of(2026, 11, 29, 15, 0);

  public static MemberTermsAgreementFixture builder() {
    return new MemberTermsAgreementFixture();
  }

  public MemberTermsAgreement build() {
    MemberTermsAgreement agreement =
        MemberTermsAgreement.builder()
            .memberId(memberId)
            .type(type)
            .version(version)
            .agreed(agreed)
            .agreedAt(agreedAt)
            .build();
    setField(agreement, "id", id);
    return agreement;
  }
}
