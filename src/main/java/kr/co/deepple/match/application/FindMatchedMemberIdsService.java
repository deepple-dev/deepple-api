package kr.co.deepple.match.application;

import java.util.Collection;
import java.util.Set;
import kr.co.deepple.match.application.port.in.FindMatchedMemberIdsUseCase;
import kr.co.deepple.match.application.port.out.MatchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FindMatchedMemberIdsService implements FindMatchedMemberIdsUseCase {

  private final MatchRepository matchRepository;

  @Override
  @Transactional(readOnly = true)
  public Set<Long> findMatchedMemberIds(long memberId, Collection<Long> otherMemberIds) {
    if (otherMemberIds.isEmpty()) {
      return Set.of();
    }
    return matchRepository.findMatchedMemberIds(memberId, otherMemberIds);
  }
}
