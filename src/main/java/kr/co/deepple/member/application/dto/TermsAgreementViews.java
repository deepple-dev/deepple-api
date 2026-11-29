package kr.co.deepple.member.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record TermsAgreementViews(
    @Schema(description = "약관 종류별 동의 상태. 모든 약관 종류를 내려 준다") List<TermsAgreementView> agreements,
    @Schema(description = "필수 약관에 모두 동의했는지 여부. 약관 버전은 아직 확인하지 않는다") boolean requiredAgreed) {}
