package kr.co.deepple.member.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;
import kr.co.deepple.common.entity.BaseEntity;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "member_terms_agreements")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberTermsAgreement extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private long memberId;

  @Enumerated(EnumType.STRING)
  @Column(columnDefinition = "varchar(50)")
  private TermsType type;

  private String version;

  private boolean agreed;

  /** 동의한 시각. 동의하지 않았으면 null이다. */
  private LocalDateTime agreedAt;

  @Builder
  private MemberTermsAgreement(
      long memberId, TermsType type, String version, boolean agreed, LocalDateTime agreedAt) {
    this.memberId = memberId;
    this.type = type;
    this.version = version;
    this.agreed = agreed;
    this.agreedAt = agreed ? agreedAt : null;
  }

  public static MemberTermsAgreement of(
      long memberId, TermsType type, String version, boolean agreed, LocalDateTime now) {
    return MemberTermsAgreement.builder()
        .memberId(memberId)
        .type(type)
        .version(version)
        .agreed(agreed)
        .agreedAt(now)
        .build();
  }

  /** 같은 버전에 다시 동의하면 처음 동의한 시각을 그대로 둔다. */
  public void update(String version, boolean agreed, LocalDateTime now) {
    if (agreed && this.agreed && Objects.equals(this.version, version)) {
      return;
    }
    this.version = version;
    this.agreed = agreed;
    this.agreedAt = agreed ? now : null;
  }
}
