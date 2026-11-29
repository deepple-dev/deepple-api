package kr.co.deepple.community.application;

import java.util.Collection;
import java.util.Set;
import kr.co.deepple.community.application.port.in.FindApprovedProfileExchangeMemberIdsUseCase;
import kr.co.deepple.community.application.port.out.ProfileExchangeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FindApprovedProfileExchangeMemberIdsService
    implements FindApprovedProfileExchangeMemberIdsUseCase {

  private final ProfileExchangeRepository profileExchangeRepository;

  @Override
  @Transactional(readOnly = true)
  public Set<Long> findApprovedProfileExchangeMemberIds(
      long memberId, Collection<Long> otherMemberIds) {
    if (otherMemberIds.isEmpty()) {
      return Set.of();
    }
    return profileExchangeRepository.findApprovedExchangeMemberIds(memberId, otherMemberIds);
  }
}
