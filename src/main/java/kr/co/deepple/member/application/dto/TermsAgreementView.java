package kr.co.deepple.member.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import kr.co.deepple.member.domain.TermsType;

public record TermsAgreementView(
    @Schema(implementation = TermsType.class) String type,
    @Schema(description = "필수 약관 여부") boolean required,
    @Schema(description = "마지막으로 응답한 약관 버전. 응답한 적이 없으면 null이다", example = "2026-11-28")
        String version,
    @Schema(description = "동의 여부. 응답한 적이 없으면 false다") boolean agreed,
    @Schema(description = "동의한 시각(서울 시간). 동의하지 않았으면 null이다") LocalDateTime agreedAt) {}
