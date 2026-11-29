package kr.co.deepple.member.application.port.out;

import java.util.List;
import kr.co.deepple.member.domain.MemberTermsAgreement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberTermsAgreementRepository extends JpaRepository<MemberTermsAgreement, Long> {
  List<MemberTermsAgreement> findByMemberId(long memberId);
}
