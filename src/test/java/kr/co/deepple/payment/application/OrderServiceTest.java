package kr.co.deepple.payment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import kr.co.deepple.payment.fixture.OrderFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

  final long memberId = 1L;
  final long orderId = 10L;
  final String transactionId = "transactionId";
  final String productId = "productId";
  final String normalizedProductId = productId.toUpperCase();
  final int quantity = 1;
  final PaymentMethod paymentMethod = PaymentMethod.APP_STORE;

  @InjectMocks private OrderService orderService;

  @Mock private OrderRepository orderRepository;

  @Mock private HeartPurchaseOptionRepository heartPurchaseOptionRepository;

  @Mock private DistributedLockTemplate distributedLockTemplate;

  @Mock private ApplicationEventPublisher eventPublisher;

  @BeforeEach
  void setUp() {
    // 첫 구매 특가 조회 테스트는 락을 쓰지 않아요
    lenient()
        .doAnswer(invocation -> {
          invocation.<Runnable>getArgument(1).run();
          return null;
        })
        .when(distributedLockTemplate)
        .executeInTransaction(anyString(), any(Runnable.class));
  }

  @Test
  @DisplayName("거래 ID와 결제 수단으로 락 키를 만들어 락 안에서 처리한다.")
  void processInLockKeyedByTransaction() {
    // given
    when(orderRepository.findByTransactionIdAndPaymentMethod(transactionId, paymentMethod))
        .thenReturn(Optional.of(OrderFixture.builder().memberId(memberId).build()));

    // when
    orderService.processReceipt(memberId, transactionId, productId, quantity, paymentMethod);

    // then
    verify(distributedLockTemplate)
        .executeInTransaction(eq("order:APP_STORE:transactionId"), any(Runnable.class));
  }

  @Test
  @DisplayName("같은 회원의 주문이 이미 있으면 하트를 다시 지급하지 않고 정상 종료한다.")
  void succeedWithoutPurchaseWhenSameMemberOrderExists() {
    // given
    when(orderRepository.findByTransactionIdAndPaymentMethod(transactionId, paymentMethod))
        .thenReturn(Optional.of(OrderFixture.builder().memberId(memberId).build()));

    // when & then
    assertThatCode(() ->
            orderService.processReceipt(
                memberId, transactionId, productId, quantity, paymentMethod))
        .doesNotThrowAnyException();
    verify(heartPurchaseOptionRepository, never()).findByProductIdAndDeletedAtIsNull(any());
    verify(orderRepository, never()).save(any());
  }

  @Test
  @DisplayName("다른 회원의 주문이 이미 있으면 ORDER_ALREADY_EXISTS 예외를 던진다.")
  void throwExceptionWhenOtherMemberOrderExists() {
    // given
    when(orderRepository.findByTransactionIdAndPaymentMethod(transactionId, paymentMethod))
        .thenReturn(Optional.of(OrderFixture.builder().memberId(memberId + 1).build()));

    // when & then
    assertThatThrownBy(() ->
            orderService.processReceipt(
                memberId, transactionId, productId, quantity, paymentMethod))
        .isInstanceOf(DeeppleException.class)
        .hasFieldOrPropertyWithValue("errorCode", PaymentErrorCode.ORDER_ALREADY_EXISTS);
    verify(orderRepository, never()).save(any());
  }

  @Test
  @DisplayName("하트 구매 옵션이 존재하지 않는 경우 예외를 던진다.")
  void throwExceptionWhenHeartPurchaseOptionNotFound() {
    // given
    when(orderRepository.findByTransactionIdAndPaymentMethod(transactionId, paymentMethod))
        .thenReturn(Optional.empty());
    when(orderRepository.save(any(Order.class)))
        .thenReturn(OrderFixture.builder().id(orderId).build());
    when(heartPurchaseOptionRepository.findByProductIdAndDeletedAtIsNull(normalizedProductId))
        .thenReturn(Optional.empty());

    // when & then
    assertThatThrownBy(() ->
            orderService.processReceipt(
                memberId, transactionId, productId, quantity, paymentMethod))
        .isInstanceOf(DeeppleException.class)
        .hasFieldOrPropertyWithValue("errorCode", PaymentErrorCode.HEART_PURCHASE_OPTION_NOT_FOUND);
  }

  @Test
  @DisplayName("주문이 없으면 주문을 생성하고 주문 ID로 하트를 지급한다.")
  void createOrderAndPurchaseWhenOrderNotExists() {
    // given
    when(orderRepository.findByTransactionIdAndPaymentMethod(transactionId, paymentMethod))
        .thenReturn(Optional.empty());
    when(orderRepository.save(any(Order.class)))
        .thenReturn(OrderFixture.builder().id(orderId).build());
    long heartAmount = 50L;
    HeartPurchaseOption heartPurchaseOption = mock(HeartPurchaseOption.class);
    when(heartPurchaseOptionRepository.findByProductIdAndDeletedAtIsNull(normalizedProductId))
        .thenReturn(Optional.of(heartPurchaseOption));
    when(heartPurchaseOption.calculateHeartAmount(quantity)).thenReturn(heartAmount);

    // when
    orderService.processReceipt(memberId, transactionId, productId, quantity, paymentMethod);

    // then
    verify(orderRepository)
        .save(
            argThat(order ->
                order.getMemberId() == memberId
                    && order.getTransactionId().equals(transactionId)
                    && order.getPaymentMethod() == paymentMethod));
    verify(eventPublisher)
        .publishEvent(
            ArgumentMatchers.<Object>argThat(published ->
                published instanceof HeartPurchasedEvent event
                    && event.memberId() == memberId
                    && event.orderId() == orderId
                    && event.amount() == heartAmount));
  }

  @Test
  @DisplayName("결제한 적이 없으면 첫 구매 특가를 살 수 있다.")
  void firstPurchaseAvailableWhenNoOrder() {
    // given
    when(orderRepository.existsByMemberId(memberId)).thenReturn(false);

    // when & then
    assertThat(orderService.isFirstPurchaseAvailable(memberId)).isTrue();
  }

  @Test
  @DisplayName("결제한 적이 있으면(환불한 주문 포함) 첫 구매 특가를 살 수 없다.")
  void firstPurchaseUnavailableWhenOrderExists() {
    // given
    when(orderRepository.existsByMemberId(memberId)).thenReturn(true);

    // when & then
    assertThat(orderService.isFirstPurchaseAvailable(memberId)).isFalse();
  }

  @Test
  @DisplayName("첫 구매 특가를 이미 결제한 회원이 또 결제해도 하트는 지급한다.")
  void purchaseEvenWhenFirstPurchaseRepeated() {
    // given
    String firstProductId = HeartPurchaseOption.FIRST_PURCHASE_PRODUCT_ID;
    when(orderRepository.findByTransactionIdAndPaymentMethod(transactionId, paymentMethod))
        .thenReturn(Optional.empty());
    when(orderRepository.existsByMemberId(memberId)).thenReturn(true);
    when(orderRepository.save(any(Order.class)))
        .thenReturn(OrderFixture.builder().id(orderId).build());
    HeartPurchaseOption heartPurchaseOption = mock(HeartPurchaseOption.class);
    when(heartPurchaseOptionRepository.findByProductIdAndDeletedAtIsNull(firstProductId))
        .thenReturn(Optional.of(heartPurchaseOption));
    when(heartPurchaseOption.calculateHeartAmount(quantity)).thenReturn(30L);

    // when
    orderService.processReceipt(memberId, transactionId, firstProductId, quantity, paymentMethod);

    // then
    verify(orderRepository).save(any(Order.class));
    verify(eventPublisher).publishEvent(any(Object.class));
  }
}
