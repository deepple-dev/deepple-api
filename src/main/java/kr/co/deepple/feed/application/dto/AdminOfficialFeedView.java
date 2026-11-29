package kr.co.deepple.feed.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import kr.co.deepple.feed.domain.FeedStatus;
import kr.co.deepple.feed.domain.FeedTargetGender;

public record AdminOfficialFeedView(
    long feedId,
    @Schema(implementation = FeedStatus.class) String status,
    @Schema(description = "타이틀. 앱에는 보이지 않는다") String title,
    String content,
    List<FeedImageView> images,
    @Schema(description = "공개 대상 성별", implementation = FeedTargetGender.class) String targetGender,
    @Schema(description = "상단 고정 여부") boolean isPinned,
    LocalDateTime createdAt,
    @Schema(description = "공개된 시각. 공개된 적이 없으면 null") LocalDateTime publishedAt) {}
