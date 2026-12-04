package kr.co.deepple.common.config;

import io.micrometer.context.ContextRegistry;
import io.micrometer.context.integration.Slf4jThreadLocalAccessor;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.RejectedExecutionHandler;
import kr.co.deepple.common.logging.LogContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.support.ContextPropagatingTaskDecorator;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class AsyncExecutorConfig {

  public static final String EXECUTOR_BEAN_NAME = "asyncTaskExecutor";
  static final int POOL_SIZE = 8;
  static final int QUEUE_CAPACITY = 1000;

  static {
    ContextRegistry.getInstance()
        .registerThreadLocalAccessor(new Slf4jThreadLocalAccessor(LogContext.KEYS));
  }

  @Bean(EXECUTOR_BEAN_NAME)
  public ThreadPoolTaskExecutor asyncTaskExecutor(MeterRegistry meterRegistry) {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(POOL_SIZE);
    executor.setMaxPoolSize(POOL_SIZE);
    executor.setQueueCapacity(QUEUE_CAPACITY);
    executor.setRejectedExecutionHandler(abortAndRecordRejection(meterRegistry));
    executor.setWaitForTasksToCompleteOnShutdown(true);
    executor.setAwaitTerminationSeconds(5);
    executor.setThreadNamePrefix("custom-async-");
    executor.setTaskDecorator(new ContextPropagatingTaskDecorator());
    return executor;
  }

  private RejectedExecutionHandler abortAndRecordRejection(MeterRegistry meterRegistry) {
    Counter rejected =
        Counter.builder("executor.rejected")
            .tag("name", EXECUTOR_BEAN_NAME)
            .description("실행하지 못하고 거절한 비동기 작업 수")
            .register(meterRegistry);
    return (task, pool) -> {
      rejected.increment();
      throw new RejectedExecutionException(
          "비동기 작업을 실행할 수 없어 거절했습니다. active=%d, queued=%d, shutdown=%b"
              .formatted(pool.getActiveCount(), pool.getQueue().size(), pool.isShutdown()));
    };
  }
}
