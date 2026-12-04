package kr.co.deepple.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import kr.co.deepple.common.event.Event;
import kr.co.deepple.common.event.EventMetadata;
import kr.co.deepple.common.logging.LogContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

class AsyncConfigTest {

  private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
  private final ThreadPoolTaskExecutor executor =
      new AsyncExecutorConfig().asyncTaskExecutor(meterRegistry);

  @BeforeEach
  void setUp() {
    executor.initialize();
  }

  @AfterEach
  void tearDown() {
    executor.shutdown();
    MDC.clear();
  }

  @Test
  @DisplayName("비동기 작업에 요청 스레드의 로그 문맥(MDC)을 전달한다.")
  void propagateLogContext() throws Exception {
    MDC.put(LogContext.USER_ID, "42");
    MDC.put(LogContext.HTTP_ROUTE, "/match/{id}");
    CompletableFuture<Map<String, String>> captured = new CompletableFuture<>();

    executor.execute(() -> captured.complete(MDC.getCopyOfContextMap()));

    assertThat(captured.get(5, TimeUnit.SECONDS))
        .containsEntry(LogContext.USER_ID, "42")
        .containsEntry(LogContext.HTTP_ROUTE, "/match/{id}");
  }

  @Test
  @DisplayName("비동기 작업이 끝나면 작업 스레드의 로그 문맥을 지운다.")
  void clearLogContextAfterTask() throws Exception {
    executor.setCorePoolSize(1);
    executor.setMaxPoolSize(1);
    MDC.put(LogContext.USER_ID, "42");
    CompletableFuture<String> firstThread = new CompletableFuture<>();
    executor.execute(() -> firstThread.complete(Thread.currentThread().getName()));
    firstThread.get(5, TimeUnit.SECONDS);
    MDC.remove(LogContext.USER_ID);
    CompletableFuture<String> secondThread = new CompletableFuture<>();
    CompletableFuture<String> captured = new CompletableFuture<>();

    executor.execute(() -> {
      secondThread.complete(Thread.currentThread().getName());
      captured.complete(MDC.get(LogContext.USER_ID));
    });

    assertThat(secondThread.get(5, TimeUnit.SECONDS)).isEqualTo(firstThread.get());
    assertThat(captured.get(5, TimeUnit.SECONDS)).isNull();
  }

  @Test
  @DisplayName("비동기 작업 실패 로그에 이벤트 이름과 이벤트 ID를 남긴다.")
  void logEventIdOnFailure() throws Exception {
    Logger logger = (Logger) LoggerFactory.getLogger(AsyncConfig.class);
    ListAppender<ILoggingEvent> appender = new ListAppender<>();
    appender.start();
    logger.addAppender(appender);
    Method method = TestHandler.class.getMethod("handle", TestEvent.class);
    TestEvent event = new TestEvent(EventMetadata.create());

    try {
      new AsyncConfig(executor)
          .getAsyncUncaughtExceptionHandler()
          .handleUncaughtException(new IllegalStateException("실패"), method, event);
    } finally {
      logger.detachAppender(appender);
    }

    ILoggingEvent logged = appender.list.getFirst();
    assertThat(logged.getMDCPropertyMap()).containsEntry(LogContext.EVENT_ACTION, "TestEvent");
    assertThat(logged.getKeyValuePairs())
        .extracting(pair -> pair.key + "=" + pair.value)
        .containsExactlyInAnyOrder(
            "code.function.name=TestHandler.handle", "eventId=" + event.id());
    assertThat(MDC.get(LogContext.EVENT_ACTION)).isNull();
  }

  @Test
  @DisplayName("대기열까지 가득 차면 호출한 스레드에서 실행하지 않고 거절하며 거절 수를 센다.")
  void rejectWithoutRunningOnCallerThread() throws Exception {
    CountDownLatch release = new CountDownLatch(1);
    try {
      fill(release);
      AtomicBoolean ran = new AtomicBoolean();

      assertThatThrownBy(() -> executor.execute(() -> ran.set(true)))
          .isInstanceOf(TaskRejectedException.class);

      assertThat(ran).isFalse();
      assertThat(
              meterRegistry
                  .get("executor.rejected")
                  .tag("name", AsyncExecutorConfig.EXECUTOR_BEAN_NAME)
                  .counter()
                  .count())
          .isEqualTo(1.0);
    } finally {
      release.countDown();
    }
  }

  private void fill(CountDownLatch release) throws InterruptedException {
    CountDownLatch started = new CountDownLatch(AsyncExecutorConfig.POOL_SIZE);
    for (int i = 0; i < AsyncExecutorConfig.POOL_SIZE; i++) {
      executor.execute(() -> {
        started.countDown();
        awaitQuietly(release);
      });
    }
    assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
    for (int i = 0; i < AsyncExecutorConfig.QUEUE_CAPACITY; i++) {
      executor.execute(() -> awaitQuietly(release));
    }
  }

  private static void awaitQuietly(CountDownLatch latch) {
    try {
      latch.await(10, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  record TestEvent(EventMetadata metadata) implements Event {}

  static class TestHandler {

    public void handle(TestEvent event) {}
  }
}
