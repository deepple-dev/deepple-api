package kr.co.deepple.profile.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import kr.co.deepple.common.config.ApiTags;
import kr.co.deepple.common.security.CurrentMemberId;
import kr.co.deepple.profile.application.MemberProfileQueryService;
import kr.co.deepple.profile.application.dto.MemberInfoView;
import kr.co.deepple.profile.application.dto.MemberProfileResponse;
import kr.co.deepple.profile.application.dto.ProfileAccessView;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = ApiTags.MEMBER)
@RestController
@RequestMapping("/member")
@RequiredArgsConstructor
public class MemberProfileQueryController {

  private final MemberProfileQueryService memberProfileQueryService;

  @Operation(summary = "회원(자기 자신) 정보 캐싱용 API")
  @GetMapping("/cache")
  public ResponseEntity<MemberInfoView> getMyInfoCache(@CurrentMemberId long memberId) {
    return ResponseEntity.ok(memberProfileQueryService.getInfoCache(memberId));
  }

  @Operation(
      summary = "상대방 프로필 조회 API",
      description =
          "볼 수 없으면 403 PROFILE_ACCESS_DENIED로 거절하고, 본문 reason에 이유를 준다(값은 "
              + "GET /member/{memberId}/profile-access의 reason과 같다).")
  @GetMapping("/{memberId}")
  public ResponseEntity<MemberProfileResponse> getOtherProfile(
      @CurrentMemberId long memberId, @PathVariable("memberId") long otherMemberId) {
    return ResponseEntity.ok(memberProfileQueryService.getMemberProfile(memberId, otherMemberId));
  }

  @Operation(
      summary = "상대방 프로필 접근 가능 여부 조회",
      description =
          "프로필 화면을 열기 전에 GET /member/{memberId}를 볼 수 있는지와 볼 수 없는 이유를 확인한다. "
              + "프로필 조회와 같은 규칙이다. 상대 회원이 없으면 404 MEMBER_NOT_FOUND다.")
  @GetMapping("/{memberId}/profile-access")
  public ResponseEntity<ProfileAccessView> getProfileAccess(
      @CurrentMemberId long memberId, @PathVariable("memberId") long otherMemberId) {
    return ResponseEntity.ok(memberProfileQueryService.getProfileAccess(memberId, otherMemberId));
  }
}
