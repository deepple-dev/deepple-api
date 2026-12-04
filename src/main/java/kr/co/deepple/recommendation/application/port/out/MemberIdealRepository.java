package kr.co.deepple.recommendation.application.port.out;

import java.util.Optional;
import kr.co.deepple.recommendation.domain.MemberIdeal;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberIdealRepository extends JpaRepository<MemberIdeal, Long> {
  @EntityGraph(attributePaths = {"hobbies", "cities"})
  Optional<MemberIdeal> findByMemberId(long memberId);

  boolean existsByMemberId(long memberId);
}
