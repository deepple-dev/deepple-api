package kr.co.deepple.common.config;

import java.util.concurrent.Executor;
import kr.co.deepple.common.event.Event;
import kr.co.deepple.common.logging.LogContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Slf4j
@Configuration
@EnableAsync
@RequiredArgsConstructor
public class AsyncConfig implements AsyncConfigurer {

  @Qualifier(AsyncExecutorConfig.EXECUTOR_BEAN_NAME)
  private final ThreadPoolTaskExecutor asyncTaskExecutor;

  @Override
  public Executor getAsyncExecutor() {
    return asyncTaskExecutor;
  }

  @Override
  public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
    return (exception, method, params) -> {
      String previous =
          LogContext.putEventAction(LogContext.resolveEventAction(method.getName(), params));
      try {
        LoggingEventBuilder event =
            log.atError()
                .setCause(exception)
                .addKeyValue(
                    "code.function.name",
                    method.getDeclaringClass().getSimpleName() + "." + method.getName());
        if (params.length > 0 && params[0] instanceof Event domainEvent) {
          event = event.addKeyValue("eventId", domainEvent.id());
        }
        event.log("비동기 작업 실패");
      } finally {
        LogContext.restoreEventAction(previous);
      }
    };
  }
}
