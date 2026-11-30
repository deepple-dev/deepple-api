package kr.co.deepple.auth.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import kr.co.deepple.auth.domain.AdminRole;

public record AdminMeResponse(
    long adminId,
    String email,
    String name,
    @Schema(implementation = AdminRole.class) String role) {}
