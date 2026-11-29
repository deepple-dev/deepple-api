package kr.co.deepple.match.application.port.out;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import kr.co.deepple.match.domain.Match;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MatchRepository extends JpaRepository<Match, Long> {
  @Query(
      value =
          """
          SELECT CASE WHEN COUNT(m) > 0 THEN true ELSE false
          END
          FROM Match m
          WHERE ((m.requesterId = :memberId AND m.responderId = :anotherMemberId)
          OR (m.requesterId = :anotherMemberId AND m.responderId = :memberId))
          AND m.status <> 'EXPIRED' AND m.status <> 'REJECT_CHECKED'
          """)
  boolean existsActiveMatchBetween(long memberId, long anotherMemberId);

  @Query(
      value =
          """
          SELECT m
          FROM Match m
          WHERE ((m.requesterId = :memberId AND m.responderId = :anotherMemberId)
          OR (m.requesterId = :anotherMemberId AND m.responderId = :memberId))
          AND m.status <> 'EXPIRED' AND m.status <> 'REJECT_CHECKED'
          """)
  Optional<Match> findActiveMatchBetween(long memberId, long anotherMemberId);

  @Query(
      value =
          """
          SELECT CASE WHEN COUNT(m) > 0 THEN true ELSE false
          END
          FROM Match m
          WHERE m.requesterId = :requesterId AND m.responderId = :responderId
          AND m.status <> 'REJECT_CHECKED' AND m.status <> 'REJECTED'
          """)
  boolean existsReceivedMatchRequest(long responderId, long requesterId);

  Optional<Match> findByIdAndRequesterId(long id, long requesterId);

  @Query(
      """
      SELECT m
      FROM Match m
      WHERE m.requesterId = :memberId OR m.responderId = :memberId
      """)
  List<Match> findAllOfMember(long memberId);

  @Query(
      """
      SELECT m
      FROM Match m
      WHERE (m.requesterId = :memberId AND m.responderId = :anotherMemberId)
      OR (m.requesterId = :anotherMemberId AND m.responderId = :memberId)
      """)
  List<Match> findAllBetween(long memberId, long anotherMemberId);

  Optional<Match> findByIdAndResponderId(long id, long responderId);

  @Query("SELECT m.requesterId FROM Match m WHERE m.responderId = :responderId")
  Set<Long> findRequesterIdsByResponderId(long responderId);

  @Query("SELECT m.responderId FROM Match m WHERE m.requesterId = :requesterId")
  Set<Long> findResponderIdsByRequesterId(long requesterId);

  @Query(
      """
      SELECT CASE WHEN m.requesterId = :memberId THEN m.responderId ELSE m.requesterId END
      FROM Match m
      WHERE m.status = 'MATCHED'
      AND ((m.requesterId = :memberId AND m.responderId IN :otherMemberIds)
      OR (m.responderId = :memberId AND m.requesterId IN :otherMemberIds))
      """)
  Set<Long> findMatchedMemberIds(long memberId, Collection<Long> otherMemberIds);
}
