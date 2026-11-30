package kr.co.deepple.feed.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import kr.co.deepple.feed.domain.FeedStatus;
import org.springframework.format.annotation.DateTimeFormat;

public record AdminOfficialFeedSearchCondition(
    @Schema(implementation = FeedStatus.class, description = "PUBLISHED·HIDDEN 중 하나. 보내지 않으면 모든 상태")
        String status,
    @Schema(description = "등록일 시작(포함)") @DateTimeFormat(pattern = "yyyy-MM-dd")
        LocalDate createdDateGoe,
    @Schema(description = "등록일 끝(포함)") @DateTimeFormat(pattern = "yyyy-MM-dd")
        LocalDate createdDateLoe) {}
