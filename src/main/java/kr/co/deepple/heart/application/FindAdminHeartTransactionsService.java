package kr.co.deepple.heart.application;

import static java.util.stream.Collectors.toSet;

import java.util.Map;
import java.util.Set;
import kr.co.deepple.heart.application.dto.AdminHeartTransactionSearchCondition;
import kr.co.deepple.heart.application.dto.AdminHeartTransactionView;
import kr.co.deepple.heart.application.port.in.FindAdminHeartTransactionsUseCase;
import kr.co.deepple.heart.application.port.out.AdminHeartTransactionQueryRepository;
import kr.co.deepple.member.application.port.in.FindMemberIdsUseCase;
import kr.co.deepple.member.application.port.in.FindMemberSummaryUseCase;
import kr.co.deepple.member.application.port.in.MemberSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FindAdminHeartTransactionsService implements FindAdminHeartTransactionsUseCase {

  private final AdminHeartTransactionQueryRepository adminHeartTransactionQueryRepository;
  private final FindMemberIdsUseCase findMemberIdsUseCase;
  private final FindMemberSummaryUseCase findMemberSummaryUseCase;

  @Override
  public Page<AdminHeartTransactionView> findAdminHeartTransactions(
      AdminHeartTransactionSearchCondition condition, Pageable pageable) {
    Page<AdminHeartTransactionView> page =
        adminHeartTransactionQueryRepository.findPage(
            condition, findMemberIds(condition), pageable);
    Map<Long, MemberSummary> summaries =
        findMemberSummaryUseCase.findMemberSummaries(
            page.getContent().stream().map(AdminHeartTransactionView::memberId).collect(toSet()));
    return page.map(view -> view.withNickname(nicknameOf(summaries.get(view.memberId()))));
  }

  private String nicknameOf(MemberSummary summary) {
    return summary == null ? null : summary.nickname();
  }

  private Set<Long> findMemberIds(AdminHeartTransactionSearchCondition condition) {
    if (condition.nickname() == null && condition.phoneNumber() == null) {
      return null;
    }
    return findMemberIdsUseCase.findMemberIds(condition.nickname(), condition.phoneNumber());
  }
}
