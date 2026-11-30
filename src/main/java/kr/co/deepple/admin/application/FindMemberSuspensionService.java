package kr.co.deepple.admin.application;

import java.util.Optional;
import kr.co.deepple.admin.application.port.in.FindMemberSuspensionUseCase;
import kr.co.deepple.admin.application.port.in.MemberSuspension;
import kr.co.deepple.admin.application.port.out.SuspensionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FindMemberSuspensionService implements FindMemberSuspensionUseCase {

  private final SuspensionRepository suspensionRepository;

  @Override
  @Transactional(readOnly = true)
  public Optional<MemberSuspension> findMemberSuspension(long memberId) {
    return suspensionRepository
        .findByMemberId(memberId)
        .map(suspension ->
            new MemberSuspension(suspension.getStatus().name(), suspension.getExpireAt()));
  }
}
