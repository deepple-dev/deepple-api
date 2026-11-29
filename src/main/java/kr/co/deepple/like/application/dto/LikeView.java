package kr.co.deepple.like.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

public record LikeView(
    long likeId,
    long opponentId,
    @Schema(description = "대표 프로필 사진. 나와 매칭이 성사됐거나 프로필 교환이 수락된 회원만 주고, 그 밖에는 null이다")
        String profileImageUrl,
    String nickname,
    @Schema(description = "지역. 값은 회원 프로필의 city와 같다", example = "SEOUL") String city,
    Integer age,
    boolean isMutualLike,
    LocalDateTime createdAt,
    @Schema(
            description =
                "연애고사 대표 유형 코드. 값은 회원 프로필 memberInfo.personalityType과 같고, 테스트를 하지 않았으면 null이다. "
                    + "사진이 null이면 앱은 이 유형의 캐릭터를 보여 준다",
            example = "DECISIVE_INDEPENDENT")
        String personalityType) {}
