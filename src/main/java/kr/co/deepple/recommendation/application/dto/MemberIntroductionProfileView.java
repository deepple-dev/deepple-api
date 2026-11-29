package kr.co.deepple.recommendation.application.dto;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record MemberIntroductionProfileView(
    long memberId,
    @Schema(description = "대표 프로필 사진. 나와 매칭이 성사됐거나 프로필 교환이 수락된 회원만 주고, 그 밖에는 null이다")
        String profileImageUrl,
    Integer age,
    String nickname,
    @Schema(description = "지역. 값은 회원 프로필의 city와 같다", example = "SEOUL") String city,
    @Schema(description = "세부 지역. 값은 회원 프로필의 district와 같다", example = "GANGNAM_GU") String district,
    @ArraySchema(schema = @Schema(description = "취미. 값은 회원 프로필의 hobbies와 같다", example = "TRAVEL"))
        List<String> hobbies,
    @Schema(description = "MBTI. 값은 회원 프로필의 mbti와 같다", example = "ENFP") String mbti,
    @Schema(description = "종교. 값은 회원 프로필의 religion과 같다", example = "NONE") String religion,
    @Schema(description = "내가 보낸 좋아요 단계. 값은 좋아요의 level과 같다", example = "INTERESTED")
        String likeLevel,
    boolean isIntroduced,
    @Schema(
            description =
                "연애고사 대표 유형 코드. 값은 회원 프로필 memberInfo.personalityType과 같고, 테스트를 하지 않았으면 null이다. "
                    + "사진이 null이면 앱은 이 유형의 캐릭터를 보여 준다",
            example = "DECISIVE_INDEPENDENT")
        String personalityType) {}
