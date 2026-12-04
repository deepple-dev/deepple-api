package kr.co.deepple.common.event;

import kr.co.deepple.common.config.AsyncExecutorConfig;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FailedEventResubmitter {

  private static final int MAX_ATTEMPTS = 10;
  private static final int READ_SIZE = 500;

  private final FailedEventPublications failedEventPublications;

  @Qualifier(AsyncExecutorConfig.EXECUTOR_BEAN_NAME)
  private final ThreadPoolTaskExecutor asyncTaskExecutor;

  @Scheduled(cron = "${scheduler.event-resubmission-cron}")
  @SchedulerLock(name = "resubmitFailedEvents", lockAtMostFor = "5m", lockAtLeastFor = "30s")
  public void resubmitOnSchedule() {
    resubmit();
  }

  public void resubmit() {
    int readSize =
        Math.min(
            READ_SIZE, asyncTaskExecutor.getThreadPoolExecutor().getQueue().remainingCapacity());
    if (readSize == 0) {
      return;
    }
    failedEventPublications.resubmit(
        ResubmissionOptions.defaults()
            .withMaxInFlight(READ_SIZE)
            .withBatchSize(readSize)
            .withFilter(publication -> publication.getCompletionAttempts() < MAX_ATTEMPTS));
  }
}
