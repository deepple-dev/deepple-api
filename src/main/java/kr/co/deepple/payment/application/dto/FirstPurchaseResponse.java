package kr.co.deepple.payment.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record FirstPurchaseResponse(
    @Schema(description = "첫 구매 특가 상품(APP_ITEM_HEART_30_FIRST)을 살 수 있는지. 결제한 적이 없으면 true")
        boolean available) {}
