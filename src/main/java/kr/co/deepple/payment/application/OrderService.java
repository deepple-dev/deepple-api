package kr.co.deepple.payment.application;

import java.util.Optional;
import kr.co.deepple.common.exception.DeeppleException;
import kr.co.deepple.common.lock.DistributedLockTemplate;
import kr.co.deepple.payment.application.port.out.HeartPurchaseOptionRepository;
import kr.co.deepple.payment.application.port.out.OrderRepository;
import kr.co.deepple.payment.domain.HeartPurchaseOption;
import kr.co.deepple.payment.domain.Order;
import kr.co.deepple.payment.domain.PaymentErrorCode;
import kr.co.deepple.payment.domain.PaymentMethod;
import kr.co.deepple.payment.event.HeartPurchasedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

  private final OrderRepository orderRepository;
  private final HeartPurchaseOptionRepository heartPurchaseOptionRepository;
  private final DistributedLockTemplate distributedLockTemplate;
  private final ApplicationEventPublisher eventPublisher;

  public void processReceipt(
      long memberId,
      String transactionId,
      String productId,
      int quantity,
      PaymentMethod paymentMethod) {
    distributedLockTemplate.executeInTransaction(
        lockKey(transactionId, paymentMethod),
        () -> processReceiptInLock(memberId, transactionId, productId, quantity, paymentMethod));
  }

  private void processReceiptInLock(
      long memberId,
      String transactionId,
      String productId,
      int quantity,
      PaymentMethod paymentMethod) {
    Optional<Order> existingOrder =
        orderRepository.findByTransactionIdAndPaymentMethod(transactionId, paymentMethod);
    if (existingOrder.isPresent()) {
      verifyOrderedBy(existingOrder.get(), memberId);
      log.atInfo()
          .addKeyValue("transactionId", transactionId)
          .addKeyValue("paymentMethod", paymentMethod)
          .log("이미 처리된 결제");
      return;
    }

    warnIfFirstPurchaseRepeated(memberId, transactionId, productId);
    Order order = orderRepository.save(Order.of(memberId, transactionId, paymentMethod));
    purchaseHeart(memberId, order.getId(), productId, quantity);
    log.atInfo()
        .addKeyValue("transactionId", transactionId)
        .addKeyValue("productId", productId)
        .addKeyValue("quantity", quantity)
        .addKeyValue("paymentMethod", paymentMethod)
        .log("결제 완료");
  }

  /** 결제한 적이 없어 첫 구매 특가를 살 수 있는지 (환불한 주문도 결제한 것으로 본다) */
  public boolean isFirstPurchaseAvailable(long memberId) {
    return !orderRepository.existsByMemberId(memberId);
  }

  /**
   * 첫 구매 특가를 이미 결제한 회원이 또 결제한 경우. 스토어는 이미 돈을 받았으니 하트는 그대로 지급하고 기록만 남긴다. (앱이 특가를 숨기기 전에 두 기기에서 동시에
   * 결제하면 생길 수 있다)
   */
  private void warnIfFirstPurchaseRepeated(long memberId, String transactionId, String productId) {
    if (HeartPurchaseOption.isFirstPurchaseProduct(productId)
        && orderRepository.existsByMemberId(memberId)) {
      log.atWarn()
          .addKeyValue("memberId", memberId)
          .addKeyValue("transactionId", transactionId)
          .log("첫 구매 특가를 이미 결제한 회원이 다시 결제함");
    }
  }

  private String lockKey(String transactionId, PaymentMethod paymentMethod) {
    return "order:" + paymentMethod + ":" + transactionId;
  }

  private void verifyOrderedBy(Order order, long memberId) {
    if (!order.isOrderedBy(memberId)) {
      throw new DeeppleException(
          PaymentErrorCode.ORDER_ALREADY_EXISTS,
          "transactionId="
              + order.getTransactionId()
              + ", paymentMethod="
              + order.getPaymentMethod());
    }
  }

  public long calculateHeartAmount(String productId, int quantity) {
    return heartPurchaseOptionRepository
        .findByProductIdAndDeletedAtIsNull(productId.toUpperCase())
        .orElseThrow(() ->
            new DeeppleException(
                PaymentErrorCode.HEART_PURCHASE_OPTION_NOT_FOUND,
                "하트 구매 옵션이 존재하지 않습니다. product id:" + productId))
        .calculateHeartAmount(quantity);
  }

  private void purchaseHeart(long memberId, long orderId, String productId, int quantity) {
    eventPublisher.publishEvent(
        HeartPurchasedEvent.of(memberId, orderId, calculateHeartAmount(productId, quantity)));
  }
}
