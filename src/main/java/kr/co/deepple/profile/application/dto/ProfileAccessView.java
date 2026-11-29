package kr.co.deepple.profile.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import kr.co.deepple.profile.domain.ProfileAccessDeniedReason;

public record ProfileAccessView(
    @Schema(description = "상대 프로필(GET /member/{memberId})을 볼 수 있는지", example = "false")
        boolean canView,
    @Schema(
            description =
                "볼 수 없는 이유. canView가 true면 null이다 - PROFILE_EXCHANGE_PENDING: 내가 보낸 프로필 교환을 "
                    + "상대가 아직 수락하지 않음, PROFILE_EXCHANGE_REQUIRED: 프로필 교환을 요청하고 상대가 수락해야 "
                    + "볼 수 있음, PROFILE_UNAVAILABLE: 탈퇴·휴면·정지·차단·거절된 교환 등으로 지금은 볼 수 없음",
            example = "PROFILE_EXCHANGE_PENDING",
            nullable = true)
        ProfileAccessDeniedReason reason) {

  public static ProfileAccessView allowed() {
    return new ProfileAccessView(true, null);
  }

  public static ProfileAccessView denied(ProfileAccessDeniedReason reason) {
    return new ProfileAccessView(false, reason);
  }
}
