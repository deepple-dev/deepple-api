package kr.co.deepple.common.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.awaitility.Awaitility.await;

import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import kr.co.deepple.common.config.AsyncExecutorConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.modulith.events.core.EventPublicationRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@DisplayName("비동기 실행기 거절 통합 테스트")
class AsyncTaskRejectionIntegrationTest extends EventPublicationIntegrationTestSupport {

  @Autowired
  @Qualifier(AsyncExecutorConfig.EXECUTOR_BEAN_NAME)
  private ThreadPoolTaskExecutor asyncTaskExecutor;

  @Autowired private EventPublicationRegistry eventPublicationRegistry;

  @Autowired private FailedEventResubmitter failedEventResubmitter;

  @Autowired private MeterRegistry meterRegistry;

  @Test
  @DisplayName("실행기가 가득 차면 커밋한 스레드는 리스너를 직접 실행하지 않고, 이벤트 기록은 미완료로 남았다가 재제출로 처리된다.")
  void leavePublicationIncompleteWhenExecutorIsFull() {
    // given
    RegistryTestEvent event = RegistryTestEvent.of("note");
    double rejectedBefore = rejectedCount();
    CountDownLatch release = new CountDownLatch(1);

    try {
      fill(release);

      // when
      assertThatCode(() -> publishEvent(event)).doesNotThrowAnyException();

      // then
      assertThat(handler.callCount(event.id())).isZero();
      assertThat(findPublication(event.id()).get("status")).isEqualTo("PUBLISHED");
      assertThat(rejectedCount()).isEqualTo(rejectedBefore + 1);
    } finally {
      release.countDown();
    }
    awaitDrained();

    eventPublicationRegistry.markStalePublicationsFailed(status -> Duration.ofNanos(1L));
    assertThat(findPublication(event.id()).get("status")).isEqualTo("FAILED");

    failedEventResubmitter.resubmit();

    awaitStatus(event.id(), "COMPLETED");
    assertThat(handler.callCount(event.id())).isEqualTo(1);
  }

  @Test
  @DisplayName("실행기 대기열이 가득 차 있으면 재제출하지 않아 시도 횟수를 쓰지 않는다.")
  void skipResubmissionWhenExecutorIsFull() {
    // given
    RegistryTestEvent event = publishFailedEvent();
    handler.succeedFor(event.id());
    CountDownLatch release = new CountDownLatch(1);

    try {
      fill(release);

      // when
      failedEventResubmitter.resubmit();

      // then
      assertThat(findPublication(event.id()))
          .containsEntry("status", "FAILED")
          .containsEntry("completion_attempts", 1);
    } finally {
      release.countDown();
    }
    awaitDrained();

    failedEventResubmitter.resubmit();

    awaitStatus(event.id(), "COMPLETED");
  }

  private void fill(CountDownLatch release) {
    for (int i = 0; i < asyncTaskExecutor.getMaxPoolSize(); i++) {
      asyncTaskExecutor.execute(() -> awaitQuietly(release));
    }
    await()
        .atMost(Duration.ofSeconds(5))
        .until(() -> asyncTaskExecutor.getActiveCount() == asyncTaskExecutor.getMaxPoolSize());
    int remaining = asyncTaskExecutor.getThreadPoolExecutor().getQueue().remainingCapacity();
    for (int i = 0; i < remaining; i++) {
      asyncTaskExecutor.execute(() -> awaitQuietly(release));
    }
  }

  private void awaitDrained() {
    await()
        .atMost(Duration.ofSeconds(10))
        .until(
            () -> asyncTaskExecutor.getQueueSize() == 0 && asyncTaskExecutor.getActiveCount() == 0);
  }

  private double rejectedCount() {
    return meterRegistry
        .get("executor.rejected")
        .tag("name", AsyncExecutorConfig.EXECUTOR_BEAN_NAME)
        .counter()
        .count();
  }

  private static void awaitQuietly(CountDownLatch latch) {
    try {
      latch.await(30, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
