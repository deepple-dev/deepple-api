package kr.co.deepple.common.lock;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Component
@RequiredArgsConstructor
public class DistributedLockTemplate {

  private static final String KEY_PREFIX = "LOCK:";
  private static final Duration DEFAULT_WAIT = Duration.ofSeconds(3L);

  private final RedissonClient redissonClient;
  private final TransactionTemplate transactionTemplate;

  public void execute(@NonNull String key, @NonNull Runnable action) {
    execute(key, DEFAULT_WAIT, action);
  }

  public void execute(@NonNull String key, @NonNull Duration wait, @NonNull Runnable action) {
    RLock lock = redissonClient.getLock(KEY_PREFIX + key);
    if (!tryLock(lock, key, wait)) {
      throw new CannotAcquireLockException("락을 획득하지 못했습니다. key=" + key);
    }
    runAndUnlock(lock, key, action);
  }

  public void executeIfAvailable(@NonNull String key, @NonNull Runnable action) {
    RLock lock = redissonClient.getLock(KEY_PREFIX + key);
    if (!tryLock(lock, key, Duration.ZERO)) {
      return;
    }
    runAndUnlock(lock, key, action);
  }

  public void executeInTransaction(@NonNull String key, @NonNull Runnable action) {
    executeInTransaction(key, DEFAULT_WAIT, action);
  }

  public void executeInTransaction(
      @NonNull String key, @NonNull Duration wait, @NonNull Runnable action) {
    validateNoActiveTransaction(key);
    execute(key, wait, () -> transactionTemplate.executeWithoutResult(status -> action.run()));
  }

  private void runAndUnlock(RLock lock, String key, Runnable action) {
    try {
      action.run();
    } finally {
      unlock(lock, key);
    }
  }

  private boolean tryLock(RLock lock, String key, Duration wait) {
    try {
      return lock.tryLock(wait.toMillis(), TimeUnit.MILLISECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new CannotAcquireLockException("락을 기다리는 중 인터럽트되었습니다. key=" + key, e);
    }
  }

  private void unlock(RLock lock, String key) {
    try {
      if (lock.isHeldByCurrentThread()) {
        lock.unlock();
        return;
      }
      log.atWarn().addKeyValue("lockKey", key).log("작업이 끝나기 전에 분산 락이 해제됨");
    } catch (RuntimeException e) {
      log.atWarn().addKeyValue("lockKey", key).setCause(e).log("분산 락 해제 실패");
    }
  }

  private void validateNoActiveTransaction(String key) {
    if (TransactionSynchronizationManager.isActualTransactionActive()) {
      throw new IllegalStateException("트랜잭션 안에서는 분산 락을 잡을 수 없습니다. key=" + key);
    }
  }
}
