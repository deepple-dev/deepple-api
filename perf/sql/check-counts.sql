SELECT
  f.id AS feed_id,
  fc.like_count AS saved_like_count,
  (SELECT COUNT(*) FROM feed_likes l WHERE l.feed_id = f.id) AS actual_like_count,
  fc.comment_count AS saved_comment_count,
  (SELECT COUNT(*) FROM feed_comments c WHERE c.feed_id = f.id) AS actual_comment_count
FROM feeds f
JOIN feed_counts fc ON fc.feed_id = f.id
WHERE f.id IN (1, 2, 3);
