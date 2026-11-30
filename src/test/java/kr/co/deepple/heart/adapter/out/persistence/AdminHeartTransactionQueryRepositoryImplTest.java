package kr.co.deepple.heart.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import kr.co.deepple.common.support.RepositoryTestSupport;
import kr.co.deepple.heart.application.dto.AdminHeartTransactionSearchCondition;
import kr.co.deepple.heart.application.dto.AdminHeartTransactionView;
import kr.co.deepple.heart.domain.HeartTransaction;
import kr.co.deepple.heart.domain.TransactionType;
import kr.co.deepple.heart.fixture.HeartTransactionFixture;
import kr.co.deepple.member.domain.Member;
import kr.co.deepple.member.fixture.MemberFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

class AdminHeartTransactionQueryRepositoryImplTest extends RepositoryTestSupport {

  @Autowired private TestEntityManager entityManager;

  @Autowired private AdminHeartTransactionQueryRepositoryImpl adminHeartTransactionQueryRepository;

  @Test
  @DisplayName("하트 거래 내역 페이지 조회 파라미터 순서 테스트")
  void findPage() {
    // given
    AdminHeartTransactionSearchCondition condition =
        new AdminHeartTransactionSearchCondition(null, null, null, null);
    PageRequest pageRequest = PageRequest.of(0, 10);

    HeartTransaction heartTransaction1 = createHeartTransaction(1L);
    entityManager.persist(heartTransaction1);
    entityManager.flush();

    // when
    Page<AdminHeartTransactionView> result =
        adminHeartTransactionQueryRepository.findPage(condition, null, pageRequest);

    // then
    assertThat(result).isNotNull();
    List<AdminHeartTransactionView> adminHeartTransactionViews = result.getContent();
    assertThat(adminHeartTransactionViews).hasSize(1);
    AdminHeartTransactionView adminHeartTransactionView = adminHeartTransactionViews.get(0);
    assertThat(adminHeartTransactionView.id()).isEqualTo(heartTransaction1.getId());
    assertThat(adminHeartTransactionView.transactionType())
        .isEqualTo(heartTransaction1.getTransactionType().name());
    assertThat(adminHeartTransactionView.content()).isEqualTo(heartTransaction1.getContent());
    assertThat(adminHeartTransactionView.heartAmount()).isEqualTo(heartTransaction1.getAmount());
    assertThat(adminHeartTransactionView.heartBalance())
        .isEqualTo(heartTransaction1.getBalance().getTotalBalance());
    assertThat(adminHeartTransactionView.createdAt())
        .isCloseTo(heartTransaction1.getCreatedAt(), within(1, ChronoUnit.MICROS));
  }

  @Test
  @DisplayName("회원 번호 집합을 주면 그 회원들의 하트 거래 내역만 조회한다 (닉네임으로 찾은 경우)")
  void findPageWithNicknameCondition() {
    // given
    AdminHeartTransactionSearchCondition condition =
        new AdminHeartTransactionSearchCondition("name1", null, null, null);
    PageRequest pageRequest = PageRequest.of(0, 10);

    Member member1 = createMember("01000000000", "nickname1");
    Member member2 = createMember("01011111111", "nickname2");

    entityManager.persist(member1);
    entityManager.persist(member2);
    entityManager.flush();

    HeartTransaction heartTransaction1 = createHeartTransaction(member1.getId());
    HeartTransaction heartTransaction2 = createHeartTransaction(member2.getId());

    entityManager.persist(heartTransaction1);
    entityManager.persist(heartTransaction2);
    entityManager.flush();

    // when
    Page<AdminHeartTransactionView> result =
        adminHeartTransactionQueryRepository.findPage(
            condition, Set.of(member1.getId()), pageRequest);

    // then
    assertThat(result).isNotNull();
    List<AdminHeartTransactionView> adminHeartTransactionViews = result.getContent();
    assertThat(adminHeartTransactionViews).hasSize(1);
    AdminHeartTransactionView adminHeartTransactionView = adminHeartTransactionViews.get(0);
    assertThat(adminHeartTransactionView.id()).isEqualTo(heartTransaction1.getId());
    assertThat(adminHeartTransactionView.memberId()).isEqualTo(member1.getId());
    assertThat(adminHeartTransactionView.nickname()).isNull();
  }

  @Test
  @DisplayName("회원 번호 집합을 주면 그 회원들의 하트 거래 내역만 조회한다 (전화번호로 찾은 경우)")
  void findPageWithPhoneNumberCondition() {
    // given
    AdminHeartTransactionSearchCondition condition =
        new AdminHeartTransactionSearchCondition(null, "01000000000", null, null);
    PageRequest pageRequest = PageRequest.of(0, 10);

    Member member1 = createMember("01000000000", "nickname1");
    Member member2 = createMember("01011111111", "nickname2");

    entityManager.persist(member1);
    entityManager.persist(member2);
    entityManager.flush();

    HeartTransaction heartTransaction1 = createHeartTransaction(member1.getId());
    HeartTransaction heartTransaction2 = createHeartTransaction(member2.getId());

    entityManager.persist(heartTransaction1);
    entityManager.persist(heartTransaction2);
    entityManager.flush();

    // when
    Page<AdminHeartTransactionView> result =
        adminHeartTransactionQueryRepository.findPage(
            condition, Set.of(member1.getId()), pageRequest);

    // then
    assertThat(result).isNotNull();
    List<AdminHeartTransactionView> adminHeartTransactionViews = result.getContent();
    assertThat(adminHeartTransactionViews).hasSize(1);
    AdminHeartTransactionView adminHeartTransactionView = adminHeartTransactionViews.get(0);
    assertThat(adminHeartTransactionView.id()).isEqualTo(heartTransaction1.getId());
  }

  @Test
  @DisplayName("회원 번호 집합이 비어 있으면 빈 페이지를 돌려준다")
  void findPageWithNicknameAndPhoneNumberCondition() {
    // given
    AdminHeartTransactionSearchCondition condition1 =
        new AdminHeartTransactionSearchCondition("name1", "01000000000", null, null);
    AdminHeartTransactionSearchCondition condition2 =
        new AdminHeartTransactionSearchCondition("name1", "01011111111", null, null);
    PageRequest pageRequest = PageRequest.of(0, 10);

    Member member1 = createMember("01000000000", "nickname1");
    Member member2 = createMember("01011111111", "nickname2");

    entityManager.persist(member1);
    entityManager.persist(member2);
    entityManager.flush();

    HeartTransaction heartTransaction1 = createHeartTransaction(member1.getId());
    HeartTransaction heartTransaction2 = createHeartTransaction(member2.getId());

    entityManager.persist(heartTransaction1);
    entityManager.persist(heartTransaction2);
    entityManager.flush();

    // when
    Page<AdminHeartTransactionView> result1 =
        adminHeartTransactionQueryRepository.findPage(
            condition1, Set.of(member1.getId()), pageRequest);
    Page<AdminHeartTransactionView> result2 =
        adminHeartTransactionQueryRepository.findPage(condition2, Set.of(), pageRequest);

    // then
    assertThat(result1).isNotNull();
    List<AdminHeartTransactionView> adminHeartTransactionViews = result1.getContent();
    assertThat(adminHeartTransactionViews).hasSize(1);
    AdminHeartTransactionView adminHeartTransactionView = adminHeartTransactionViews.get(0);
    assertThat(adminHeartTransactionView.id()).isEqualTo(heartTransaction1.getId());

    assertThat(result2).isEmpty();
  }

  @Test
  @DisplayName("하트 거래 내역 페이지 조회 createdDateGoe condition 테스트")
  void findPageWithCreatedDateGoeCondition() {
    // given
    HeartTransaction heartTransaction1 = createHeartTransaction(1L);
    entityManager.persist(heartTransaction1);
    entityManager.flush();

    AdminHeartTransactionSearchCondition condition1 =
        new AdminHeartTransactionSearchCondition(
            null, null, heartTransaction1.getCreatedAt().toLocalDate(), null);

    AdminHeartTransactionSearchCondition condition2 =
        new AdminHeartTransactionSearchCondition(
            null, null, heartTransaction1.getCreatedAt().toLocalDate().plusDays(1), null);
    PageRequest pageRequest = PageRequest.of(0, 10);

    // when
    Page<AdminHeartTransactionView> result1 =
        adminHeartTransactionQueryRepository.findPage(condition1, null, pageRequest);

    Page<AdminHeartTransactionView> result2 =
        adminHeartTransactionQueryRepository.findPage(condition2, null, pageRequest);

    // then
    assertThat(result1).isNotNull();
    List<AdminHeartTransactionView> adminHeartTransactionViews1 = result1.getContent();
    assertThat(adminHeartTransactionViews1).hasSize(1);
    AdminHeartTransactionView adminHeartTransactionView1 = adminHeartTransactionViews1.get(0);
    assertThat(adminHeartTransactionView1.id()).isEqualTo(heartTransaction1.getId());

    assertThat(result2).isEmpty();
  }

  @Test
  @DisplayName("하트 거래 내역 페이지 조회 createdDateLoe condition 테스트")
  void findPageWithCreatedDateLoeCondition() {
    // given
    HeartTransaction heartTransaction1 = createHeartTransaction(1L);
    entityManager.persist(heartTransaction1);
    entityManager.flush();

    AdminHeartTransactionSearchCondition condition1 =
        new AdminHeartTransactionSearchCondition(
            null, null, null, heartTransaction1.getCreatedAt().toLocalDate());

    AdminHeartTransactionSearchCondition condition2 =
        new AdminHeartTransactionSearchCondition(
            null, null, null, heartTransaction1.getCreatedAt().toLocalDate().minusDays(1));
    PageRequest pageRequest = PageRequest.of(0, 10);

    // when
    Page<AdminHeartTransactionView> result1 =
        adminHeartTransactionQueryRepository.findPage(condition1, null, pageRequest);

    Page<AdminHeartTransactionView> result2 =
        adminHeartTransactionQueryRepository.findPage(condition2, null, pageRequest);

    // then
    assertThat(result1).isNotNull();
    List<AdminHeartTransactionView> adminHeartTransactionViews1 = result1.getContent();
    assertThat(adminHeartTransactionViews1).hasSize(1);
    AdminHeartTransactionView adminHeartTransactionView1 = adminHeartTransactionViews1.get(0);
    assertThat(adminHeartTransactionView1.id()).isEqualTo(heartTransaction1.getId());

    assertThat(result2).isEmpty();
  }

  private Member createMember(String phoneNumber, String nickname) {
    Member member = MemberFixture.builder().phoneNumber(phoneNumber).nickname(nickname).build();
    entityManager.persist(member);
    return member;
  }

  private HeartTransaction createHeartTransaction(Long memberId) {
    return HeartTransactionFixture.builder()
        .memberId(memberId)
        .transactionType(TransactionType.PURCHASE)
        .content(TransactionType.PURCHASE.getDescription())
        .amount(100L)
        .build();
  }
}
