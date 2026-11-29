package kr.co.deepple.member.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record TermsAgreementsUpdateRequest(
    @Schema(description = "약관별 동의 여부. 보낸 약관만 저장하고, 보내지 않은 약관은 그대로 둔다")
        @NotEmpty(message = "약관 동의 목록은 필수입니다.")
        List<@NotNull(message = "약관 동의 항목은 비어 있을 수 없습니다.") @Valid TermsAgreementUpdateRequest>
            agreements) {}
