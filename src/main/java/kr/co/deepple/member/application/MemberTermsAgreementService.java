package kr.co.deepple.member.application;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberTermsAgreementService {

  private final MemberRepository memberRepository;
  private final MemberTermsAgreementRepository memberTermsAgreementRepository;

  @Transactional
  public void agree(long memberId, TermsAgreementsUpdateRequest request) {
    Map<TermsType, TermsAgreementUpdateRequest> requests = toRequestsByType(memberId, request);
    // 같은 회원의 동시 요청이 (member_id, type) unique를 함께 넣지 않게 회원 행을 잠근다.
    memberRepository
        .findByIdForUpdate(memberId)
        .orElseThrow(
            () -> new DeeppleException(MemberErrorCode.MEMBER_NOT_FOUND, "memberId=" + memberId));
    Map<TermsType, MemberTermsAgreement> agreements = findAgreementsByType(memberId);
    LocalDateTime now = LocalDateTime.now();
    requests.forEach((type, item) -> {
      MemberTermsAgreement agreement = agreements.get(type);
      if (agreement == null) {
        memberTermsAgreementRepository.save(
            MemberTermsAgreement.of(memberId, type, item.version(), item.agreed(), now));
        return;
      }
      agreement.update(item.version(), item.agreed(), now);
    });
  }

  @Transactional(readOnly = true)
  public TermsAgreementViews getAgreements(long memberId) {
    Map<TermsType, MemberTermsAgreement> agreements = findAgreementsByType(memberId);
    List<TermsAgreementView> views =
        Arrays.stream(TermsType.values()).map(type -> toView(type, agreements.get(type))).toList();
    boolean requiredAgreed =
        TermsType.requiredTypes().stream()
            .allMatch(type -> agreements.containsKey(type) && agreements.get(type).isAgreed());
    return new TermsAgreementViews(views, requiredAgreed);
  }

  private Map<TermsType, TermsAgreementUpdateRequest> toRequestsByType(
      long memberId, TermsAgreementsUpdateRequest request) {
    Map<TermsType, TermsAgreementUpdateRequest> requests = new EnumMap<>(TermsType.class);
    for (TermsAgreementUpdateRequest item : request.agreements()) {
      TermsType type = TermsType.from(item.type());
      if (requests.putIfAbsent(type, item) != null) {
        throw new DeeppleException(
            MemberErrorCode.DUPLICATE_TERMS_TYPE, "memberId=" + memberId + ", type=" + type);
      }
    }
    return requests;
  }

  private Map<TermsType, MemberTermsAgreement> findAgreementsByType(long memberId) {
    return memberTermsAgreementRepository.findByMemberId(memberId).stream()
        .collect(Collectors.toMap(MemberTermsAgreement::getType, Function.identity()));
  }

  private TermsAgreementView toView(TermsType type, MemberTermsAgreement agreement) {
    if (agreement == null) {
      return new TermsAgreementView(type.name(), type.isRequired(), null, false, null);
    }
    return new TermsAgreementView(
        type.name(),
        type.isRequired(),
        agreement.getVersion(),
        agreement.isAgreed(),
        agreement.getAgreedAt());
  }
}
