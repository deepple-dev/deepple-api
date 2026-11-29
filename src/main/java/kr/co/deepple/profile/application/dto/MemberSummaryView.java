package kr.co.deepple.profile.application.dto;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Set;

public record MemberSummaryView(
    long memberId,
    String nickname,
    @Schema(
            description =
                "연애고사 대표 유형 코드. 값은 피드 작성자의 personalityType과 같다 - DECISIVE_INDEPENDENT: 자기주도형, "
                    + "GROWING_RUNNING_MATE: 동반성장형, DEVOTED_ROMANTIC: 정서교감형, "
                    + "REALISTIC_SHELTER: 현실안정형, STIMULATING_ADVENTURER: 자극모험형, "
                    + "RATIONAL_CENTRIST: 이성중심형",
            example = "DECISIVE_INDEPENDENT")
        String personalityType,
    @Schema(description = "연애고사 대표 유형명", example = "자기주도형") String personalityTypeName,
    @Schema(description = "대표 프로필 사진. 나와 매칭이 성사됐거나 프로필 교환이 수락된 회원만 주고, 그 밖에는 null이다")
        String profileImageUrl,
    @Schema(description = "연 나이(올해 − 태어난 해). 출생 연도가 없으면 null이다", example = "32") Integer age,
    @Schema(description = "성별. 값은 회원 프로필의 gender와 같다", example = "MALE") String gender,
    @Schema(description = "지역. 값은 회원 프로필의 city와 같다", example = "SEOUL") String city,
    @Schema(description = "세부 지역. 값은 회원 프로필의 district와 같다", example = "DONGJAK_GU") String district,
    @Schema(description = "MBTI. 값은 회원 프로필의 mbti와 같다", example = "ISTP") String mbti,
    @ArraySchema(
            schema =
                @Schema(
                    description = "취미. 값은 회원 프로필의 hobbies와 같다",
                    example = "HIKING_AND_CLIMBING"))
        Set<String> hobbies,
    @Schema(
            description = "내가 이 회원에게 보낸 좋아요 단계. 값은 좋아요의 level과 같고, 보내지 않았으면 null이다",
            example = "INTERESTED")
        String likeLevel,
    @Schema(
            description =
                "나와 이 회원 사이의 프로필 교환 ID. 방향·상태와 관계없이 교환이 있으면 응답한다. "
                    + "상대가 신청했고(RECEIVED) 대기 중(WAITING)일 때 "
                    + "PATCH /profile-exchange/{profileExchangeId}/approve·reject에 쓴다. "
                    + "신청한 적이 없으면 null이다",
            example = "10")
        Long profileExchangeId,
    @Schema(
            description = "나와 이 회원 사이의 프로필 교환 상태. 값은 프로필 교환의 status와 같고, 신청한 적이 없으면 null이다",
            example = "WAITING")
        String profileExchangeStatus,
    @Schema(
            description = "프로필 교환을 누가 신청했는지 - SENT: 내가 신청, RECEIVED: 상대가 신청. 신청한 적이 없으면 null이다",
            example = "SENT")
        String profileExchangeDirection) {}
