package kr.co.deepple.member.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import kr.co.deepple.member.domain.TermsType;

public record TermsAgreementUpdateRequest(
    @Schema(implementation = TermsType.class) @NotBlank(message = "약관 종류는 필수입니다.") String type,
    @Schema(description = "동의한 약관 버전", example = "2026-11-28")
        @NotBlank(message = "약관 버전은 필수입니다.")
        @Size(max = 50, message = "약관 버전은 50자 이하여야 합니다.")
        String version,
    @Schema(description = "동의 여부") @NotNull(message = "동의 여부는 필수입니다.") Boolean agreed) {}
