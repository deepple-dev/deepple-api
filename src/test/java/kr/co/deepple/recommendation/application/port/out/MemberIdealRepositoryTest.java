package kr.co.deepple.recommendation.application.port.out;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import kr.co.deepple.common.support.RepositoryTestSupport;
import kr.co.deepple.recommendation.domain.MemberIdeal;
import kr.co.deepple.recommendation.fixture.MemberIdealFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Transactional(propagation = Propagation.NOT_SUPPORTED)
class MemberIdealRepositoryTest extends RepositoryTestSupport {

  private static final long MEMBER_ID = 9_001L;

  @Autowired private MemberIdealRepository memberIdealRepository;

  @AfterEach
  void tearDown() {
    memberIdealRepository.findByMemberId(MEMBER_ID).ifPresent(memberIdealRepository::delete);
  }

  @Test
  @DisplayName("회원 ID로 조회하면 트랜잭션 밖에서도 취미와 지역을 읽을 수 있다.")
  void loadHobbiesAndCitiesWithMemberIdeal() {
    // given
    memberIdealRepository.save(
        MemberIdealFixture.builder()
            .memberId(MEMBER_ID)
            .hobbies(Set.of("TRAVEL", "READING"))
            .cities(Set.of("SEOUL"))
            .build());

    // when
    MemberIdeal memberIdeal = memberIdealRepository.findByMemberId(MEMBER_ID).orElseThrow();

    // then
    assertThat(memberIdeal.getHobbies()).containsExactlyInAnyOrder("TRAVEL", "READING");
    assertThat(memberIdeal.getCities()).containsExactly("SEOUL");
  }
}
