package kr.co.deepple.feed.adapter.out.persistence;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import kr.co.deepple.feed.application.dto.HomeFeedSortKey;
import kr.co.deepple.feed.application.port.out.HomeFeedCacheRepository;
import kr.co.deepple.feed.domain.FeedAudience;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations.TypedTuple;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class HomeFeedCacheRepositoryImpl implements HomeFeedCacheRepository {

  private static final String KEY_PREFIX = "feed:home:v3:";
  private static final String LOADING_KEY_INFIX = ":loading:";
  private static final String LOADED_MARKER = "loaded";
  private static final double LOADED_MARKER_SCORE = -1.0;
  private static final double CUTOFF_MARKER_OFFSET = -2.0;
  private static final double MIN_FEED_SCORE = 0.0;
  private static final String MEMBER_FORMAT = "%019d";
  private static final int ADD_BATCH_SIZE = 1000;
  private static final Duration TTL = Duration.ofHours(1);
  private static final long NO_EXPIRE = -1L;
  private static final RedisScript<Long> ADD_IF_LOADED =
      RedisScript.of(
          """
          local marker = redis.call('ZSCORE', KEYS[1], ARGV[1])
          if not marker then
            return nil
          end
          marker = tonumber(marker)
          if marker <= -2 and tonumber(ARGV[2]) < -2 - marker then
            return 0
          end
          local added = redis.call('ZADD', KEYS[1], ARGV[2], ARGV[3])
          local removed = redis.call('ZREMRANGEBYRANK', KEYS[1], 1, -(tonumber(ARGV[4]) + 1))
          if removed > 0 then
            local oldest = redis.call('ZRANGE', KEYS[1], 1, 1, 'WITHSCORES')
            redis.call('ZADD', KEYS[1], string.format('%.0f', -2 - tonumber(oldest[2])), ARGV[1])
          end
          return added
          """,
          Long.class);

  private final StringRedisTemplate redisTemplate;

  @Override
  public boolean isLoaded(FeedAudience audience) {
    return redisTemplate.opsForZSet().score(buildKey(audience), LOADED_MARKER) != null;
  }

  @Override
  public boolean expiresWithin(FeedAudience audience, Duration duration) {
    Long remainingMillis = redisTemplate.getExpire(buildKey(audience), TimeUnit.MILLISECONDS);
    if (remainingMillis == null) {
      return false;
    }
    return remainingMillis == NO_EXPIRE
        || (remainingMillis >= 0L && remainingMillis <= duration.toMillis());
  }

  @Override
  public List<HomeFeedSortKey> findSortKeys(FeedAudience audience, long maxScore, int count) {
    Set<TypedTuple<String>> tuples =
        redisTemplate
            .opsForZSet()
            .reverseRangeByScoreWithScores(buildKey(audience), MIN_FEED_SCORE, maxScore, 0L, count);
    if (tuples == null) {
      return List.of();
    }
    return tuples.stream().map(this::toSortKey).toList();
  }

  @Override
  public void replace(FeedAudience audience, List<HomeFeedSortKey> sortKeys) {
    String loadingKey = buildKey(audience) + LOADING_KEY_INFIX + UUID.randomUUID();
    redisTemplate.opsForZSet().add(loadingKey, LOADED_MARKER, markerScore(sortKeys));
    redisTemplate.expire(loadingKey, TTL);
    for (int from = 0; from < sortKeys.size(); from += ADD_BATCH_SIZE) {
      List<HomeFeedSortKey> batch =
          sortKeys.subList(from, Math.min(from + ADD_BATCH_SIZE, sortKeys.size()));
      redisTemplate.opsForZSet().add(loadingKey, toTuples(batch));
    }
    redisTemplate.rename(loadingKey, buildKey(audience));
  }

  @Override
  public void add(FeedAudience audience, HomeFeedSortKey sortKey) {
    redisTemplate.execute(
        ADD_IF_LOADED,
        List.of(buildKey(audience)),
        LOADED_MARKER,
        String.valueOf(sortKey.score()),
        toMember(sortKey.feedId()),
        String.valueOf(MAX_FEED_COUNT));
  }

  @Override
  public void remove(FeedAudience audience, long feedId) {
    redisTemplate.opsForZSet().remove(buildKey(audience), toMember(feedId));
  }

  @Override
  public void removeAll(FeedAudience audience, Collection<Long> feedIds) {
    if (feedIds.isEmpty()) {
      return;
    }
    Object[] members = feedIds.stream().map(this::toMember).toArray();
    redisTemplate.opsForZSet().remove(buildKey(audience), members);
  }

  private double markerScore(List<HomeFeedSortKey> sortKeys) {
    if (sortKeys.size() < MAX_FEED_COUNT) {
      return LOADED_MARKER_SCORE;
    }
    long oldestScore = sortKeys.stream().mapToLong(HomeFeedSortKey::score).min().orElseThrow();
    return CUTOFF_MARKER_OFFSET - oldestScore;
  }

  private Set<TypedTuple<String>> toTuples(List<HomeFeedSortKey> sortKeys) {
    return sortKeys.stream()
        .map(sortKey -> TypedTuple.of(toMember(sortKey.feedId()), (double) sortKey.score()))
        .collect(Collectors.toSet());
  }

  private HomeFeedSortKey toSortKey(TypedTuple<String> tuple) {
    return new HomeFeedSortKey(Long.parseLong(tuple.getValue()), tuple.getScore().longValue());
  }

  private String toMember(long feedId) {
    return MEMBER_FORMAT.formatted(feedId);
  }

  private String buildKey(FeedAudience audience) {
    return KEY_PREFIX + "{" + audience.grade() + ":" + audience.gender() + "}";
  }
}
