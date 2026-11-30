package kr.co.deepple.heart.application.dto;

import com.querydsl.core.annotations.QueryProjection;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import kr.co.deepple.heart.domain.TransactionType;

public record AdminHeartTransactionView(
    long id,
    long memberId,
    @Schema(description = "회원 닉네임. 가입을 마치지 않았거나 탈퇴해 닉네임이 없으면 null") String nickname,
    LocalDateTime createdAt,
    @Schema(implementation = TransactionType.class) String transactionType,
    String content,
    long heartAmount,
    long heartBalance) {
  @QueryProjection
  public AdminHeartTransactionView {}

  public AdminHeartTransactionView withNickname(String nickname) {
    return new AdminHeartTransactionView(
        id, memberId, nickname, createdAt, transactionType, content, heartAmount, heartBalance);
  }
}
