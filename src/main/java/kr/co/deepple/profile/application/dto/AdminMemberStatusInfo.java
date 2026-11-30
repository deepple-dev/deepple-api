package kr.co.deepple.profile.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

public record AdminMemberStatusInfo(
    @Schema(description = "주요 연락 수단. 값은 회원의 primaryContactType과 같다", example = "KAKAO")
        String primaryContactType,
    boolean hasInterviewAnswer,
    int warningCount,
    boolean isDatingExamSubmitted,
    @Schema(
            description = "정지 상태. TEMPORARY(일시 정지)·PERMANENT(영구 정지) 중 하나이고, 정지되지 않았으면 null이다",
            example = "TEMPORARY")
        String suspensionStatus,
    @Schema(description = "일시 정지가 풀리는 시각. 영구 정지이거나 정지되지 않았으면 null이다")
        LocalDateTime suspensionExpireAt) {}
