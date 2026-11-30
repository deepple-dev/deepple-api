package kr.co.deepple.payment.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kr.co.deepple.common.config.ApiTags;
import kr.co.deepple.common.security.CurrentMemberId;
import kr.co.deepple.payment.application.AppStoreNotificationService;
import kr.co.deepple.payment.application.AppStorePaymentService;
import kr.co.deepple.payment.application.GooglePlayPaymentService;
import kr.co.deepple.payment.application.OrderService;
import kr.co.deepple.payment.application.dto.AppleNotificationRequest;
import kr.co.deepple.payment.application.dto.FirstPurchaseResponse;
import kr.co.deepple.payment.application.dto.GooglePlayVerifyReceiptRequest;
import kr.co.deepple.payment.application.dto.VerifyReceiptRequest;
import kr.co.deepple.payment.application.dto.VerifyReceiptResponse;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@Tag(name = ApiTags.PAYMENT)
@RestController
@RequestMapping("/payment")
@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentController {

  private final AppStorePaymentService appStorePaymentService;
  private final AppStoreNotificationService appStoreNotificationService;
  private final GooglePlayPaymentService googlePlayPaymentService;
  private final OrderService orderService;

  @Operation(summary = "첫 구매 특가를 살 수 있는지 조회", description = "결제한 적이 없는 회원만 첫 구매 특가 상품을 살 수 있습니다.")
  @GetMapping("/first-purchase")
  public ResponseEntity<FirstPurchaseResponse> getFirstPurchase(@CurrentMemberId long memberId) {
    return ResponseEntity.ok(
        new FirstPurchaseResponse(orderService.isFirstPurchaseAvailable(memberId)));
  }

  @Operation(summary = "앱스토어 결제 영수증 인증")
  @PostMapping("/app-store/verify-receipt")
  public ResponseEntity<VerifyReceiptResponse> verifyReceipt(
      @Valid @RequestBody VerifyReceiptRequest request, @CurrentMemberId long memberId) {
    return ResponseEntity.ok(appStorePaymentService.verifyReceipt(request.appReceipt(), memberId));
  }

  @Operation(summary = "Google Play 결제 영수증 인증")
  @PostMapping("/google-play/verify-receipt")
  public ResponseEntity<VerifyReceiptResponse> verifyGooglePlayReceipt(
      @Valid @RequestBody GooglePlayVerifyReceiptRequest request, @CurrentMemberId long memberId) {
    return ResponseEntity.ok(
        googlePlayPaymentService.verifyReceipt(
            request.productId(), request.purchaseToken(), memberId));
  }

  @Operation(
      summary = "App Store Server-to-Server Notifications 웹훅",
      description = "Apple에서 전송하는 알림을 처리합니다. (환불, 구독 갱신 등)")
  @PostMapping("/app-store/notifications")
  public ResponseEntity<Void> handleNotification(
      @Valid @RequestBody AppleNotificationRequest request) {
    try {
      appStoreNotificationService.handleNotification(request.signedPayload());
      return ResponseEntity.noContent().build();
    } catch (Exception e) {
      log.atError().setCause(e).log("Apple 알림 검증 실패");
      return ResponseEntity.noContent().build();
    }
  }
}
