package kr.co.deepple.heart.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.co.deepple.heart.application.dto.AdminHeartTransactionSearchCondition;
import kr.co.deepple.heart.application.dto.AdminHeartTransactionView;
import kr.co.deepple.heart.application.port.out.AdminHeartTransactionQueryRepository;
import kr.co.deepple.member.application.port.in.FindMemberIdsUseCase;
import kr.co.deepple.member.application.port.in.FindMemberSummaryUseCase;
import kr.co.deepple.member.application.port.in.MemberSummary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class FindAdminHeartTransactionsServiceTest {

  private static final Pageable PAGEABLE = PageRequest.of(0, 10);

  @Mock private AdminHeartTransactionQueryRepository adminHeartTransactionQueryRepository;

  @Mock private FindMemberIdsUseCase findMemberIdsUseCase;

  @Mock private FindMemberSummaryUseCase findMemberSummaryUseCase;

  @InjectMocks private FindAdminHeartTransactionsService findAdminHeartTransactionsService;

  @Test
  @DisplayName("닉네임이나 전화번호 조건이 있으면 회원 번호를 찾아 그 회원들의 내역만 조회한다.")
  void searchByMemberIdsWhenMemberConditionGiven() {
    AdminHeartTransactionSearchCondition condition =
        new AdminHeartTransactionSearchCondition("딥플", "01012345678", null, null);
    Page<AdminHeartTransactionView> page = new PageImpl<>(List.of(), PAGEABLE, 0);
    when(findMemberIdsUseCase.findMemberIds("딥플", "01012345678")).thenReturn(Set.of(1L, 2L));
    when(adminHeartTransactionQueryRepository.findPage(condition, Set.of(1L, 2L), PAGEABLE))
        .thenReturn(page);

    assertThat(findAdminHeartTransactionsService.findAdminHeartTransactions(condition, PAGEABLE))
        .isEqualTo(page);
  }

  @Test
  @DisplayName("닉네임과 전화번호 조건이 모두 없으면 회원을 찾지 않고 전체 내역을 조회한다.")
  void searchAllWhenNoMemberCondition() {
    AdminHeartTransactionSearchCondition condition =
        new AdminHeartTransactionSearchCondition(null, null, null, null);
    Page<AdminHeartTransactionView> page = new PageImpl<>(List.of(), PAGEABLE, 0);
    when(adminHeartTransactionQueryRepository.findPage(condition, null, PAGEABLE)).thenReturn(page);

    assertThat(findAdminHeartTransactionsService.findAdminHeartTransactions(condition, PAGEABLE))
        .isEqualTo(page);
    verifyNoInteractions(findMemberIdsUseCase);
  }

  @Test
  @DisplayName("닉네임과 전화번호 중 하나만 있어도 회원 번호를 찾는다.")
  void searchByMemberIdsWhenOnlyNicknameGiven() {
    AdminHeartTransactionSearchCondition condition =
        new AdminHeartTransactionSearchCondition("딥플", null, null, null);
    Page<AdminHeartTransactionView> page = new PageImpl<>(List.of(), PAGEABLE, 0);
    when(findMemberIdsUseCase.findMemberIds("딥플", null)).thenReturn(Set.of(1L));
    when(adminHeartTransactionQueryRepository.findPage(condition, Set.of(1L), PAGEABLE))
        .thenReturn(page);

    assertThat(findAdminHeartTransactionsService.findAdminHeartTransactions(condition, PAGEABLE))
        .isEqualTo(page);
  }

  @Test
  @DisplayName("내역마다 회원 닉네임을 채우고, 닉네임을 찾지 못한 회원은 null로 둔다.")
  void fillNicknameOfEachTransaction() {
    AdminHeartTransactionSearchCondition condition =
        new AdminHeartTransactionSearchCondition(null, null, null, null);
    LocalDateTime createdAt = LocalDateTime.of(2026, 11, 30, 12, 0);
    AdminHeartTransactionView first =
        new AdminHeartTransactionView(1L, 10L, null, createdAt, "MISSION", "미션", 30L, 30L);
    AdminHeartTransactionView second =
        new AdminHeartTransactionView(2L, 20L, null, createdAt, "MESSAGE", "메시지", -10L, 20L);
    when(adminHeartTransactionQueryRepository.findPage(condition, null, PAGEABLE))
        .thenReturn(new PageImpl<>(List.of(first, second), PAGEABLE, 2));
    when(findMemberSummaryUseCase.findMemberSummaries(Set.of(10L, 20L)))
        .thenReturn(
            Map.of(
                10L,
                new MemberSummary(
                    10L, "딥플", "FEMALE", 30, null, null, "SILVER", "ACTIVE", false, false)));

    Page<AdminHeartTransactionView> result =
        findAdminHeartTransactionsService.findAdminHeartTransactions(condition, PAGEABLE);

    assertThat(result.getContent())
        .extracting(AdminHeartTransactionView::nickname)
        .containsExactly("딥플", null);
    assertThat(result.getTotalElements()).isEqualTo(2L);
  }
}
