package kr.co.deepple.profile.domain;

/** 상대 프로필을 볼 수 없는 이유. 앱이 이유별 안내 문구를 고르는 데 쓴다. */
public enum ProfileAccessDeniedReason {
  /** 내가 보낸 프로필 교환 요청을 상대가 아직 수락하지 않았다. */
  PROFILE_EXCHANGE_PENDING,
  /** 프로필 교환으로만 볼 수 있는데 아직 교환 요청이 없다. */
  PROFILE_EXCHANGE_REQUIRED,
  /** 상대가 활동 중이 아니거나(탈퇴·휴면·정지 등) 나를 차단했거나 내 교환 요청이 거절됐다. */
  PROFILE_UNAVAILABLE
}
