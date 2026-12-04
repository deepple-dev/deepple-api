SET SESSION cte_max_recursion_depth = 1000000;

SET @members := 50000;
SET @feeds := 100000;
SET @official_feeds := 20;
SET @hot_feed_likes := 10000;
SET @hot_feed_comments := 3000;
SET @heavy_liker_likes := 5000;
SET @heavy_blocker_blocks := 500;
SET @random_blocks := 10000;
SET @now := NOW(6);
SET @start := @now - INTERVAL 90 DAY;

DROP PROCEDURE IF EXISTS seed_guard;
DELIMITER //
CREATE PROCEDURE seed_guard()
BEGIN
  IF (SELECT COUNT(*) FROM member_accounts) > 0 OR (SELECT COUNT(*) FROM feeds) > 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'seed는 빈 DB에서만 실행한다';
  END IF;
END //
DELIMITER ;
CALL seed_guard();
DROP PROCEDURE seed_guard;

DROP TABLE IF EXISTS seed_seq;
CREATE TABLE seed_seq (n INT PRIMARY KEY);
INSERT INTO seed_seq
WITH RECURSIVE s (n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM s WHERE n < GREATEST(@members, @feeds))
SELECT n FROM s;

DROP TABLE IF EXISTS seed_k;
CREATE TABLE seed_k (k INT PRIMARY KEY);
INSERT INTO seed_k
WITH RECURSIVE s (k) AS (SELECT 0 UNION ALL SELECT k + 1 FROM s WHERE k < 9999)
SELECT k FROM s;

DROP TABLE IF EXISTS seed_member;
CREATE TABLE seed_member (
  id BIGINT PRIMARY KEY,
  phone_number VARCHAR(11) NOT NULL,
  gender VARCHAR(10) NOT NULL,
  grade VARCHAR(10) NOT NULL,
  year_of_birth INT NOT NULL,
  city VARCHAR(20) NOT NULL,
  created_at DATETIME(6) NOT NULL
);
INSERT INTO seed_member
SELECT
  n,
  CONCAT('0100', LPAD(n, 7, '0')),
  IF(n % 2 = 0, 'FEMALE', 'MALE'),
  CASE WHEN FLOOR(n / 2) % 10 = 0 THEN 'DIAMOND' WHEN FLOOR(n / 2) % 10 <= 3 THEN 'GOLD' ELSE 'SILVER' END,
  1985 + n % 15,
  ELT(1 + n % 5, 'SEOUL', 'GYEONGGI', 'BUSAN', 'INCHEON', 'DAEGU'),
  @start - INTERVAL 10 DAY
FROM seed_seq
WHERE n <= @members;

INSERT INTO member_accounts (id, phone_number, status, created_at)
SELECT id, phone_number, 'ACTIVE', created_at FROM seed_member;

INSERT INTO members (
  id, is_dating_exam_submitted, is_profile_public, is_vip, year_of_birth, height, created_at,
  nickname, phone_number, activity_status, city, gender, grade, primary_contact_type,
  religion, smoking_status, drinking_status, mbti)
SELECT
  id, 0, 1, 0, year_of_birth, 155 + id % 35, created_at,
  CONCAT('u', id), phone_number, 'ACTIVE', city, gender, grade, 'PHONE_NUMBER',
  'NONE', 'NONE', 'SOCIAL', 'INFP'
FROM seed_member;

INSERT INTO feed_authors (
  id, author_type, member_id, nickname, gender, year_of_birth, city, mbti, activity_status, grade,
  profile_updated_at, profile_image_updated_at, personality_type_updated_at,
  activity_status_updated_at, grade_updated_at, created_at)
SELECT
  id + 1, 'MEMBER', id, CONCAT('u', id), gender, year_of_birth, city, 'INFP', 'ACTIVE', grade,
  created_at, created_at, created_at, created_at, created_at, created_at
FROM seed_member;

INSERT INTO feeds (
  id, type, author_id, status, content, published_at, grade, background_id,
  text_x, text_y, text_rotation, text_scale, deleted_at, created_at, target_gender)
SELECT
  f.n,
  IF(f.n % 7 = 0, 'POLL', 'TEXT'),
  m.id + 1,
  IF(f.n % 50 = 0, 'HIDDEN_BY_REPORT', 'PUBLISHED'),
  IF(f.n % 7 = 0, CONCAT('poll ', f.n), CONCAT('perf feed ', f.n)),
  @start + INTERVAL (f.n * 77) SECOND,
  m.grade,
  IF(f.n % 10 = 3, NULL, 1 + f.n % 9),
  0.5, 0.5, 0, 1,
  IF(f.n % 97 = 0, @now, NULL),
  @start + INTERVAL (f.n * 77) SECOND,
  'ALL'
FROM seed_seq f
JOIN seed_member m ON m.id = 1 + (f.n * 7919) % @members
WHERE f.n <= @feeds;

UPDATE feeds
SET author_id = 8 + 1, grade = 'SILVER', type = 'TEXT', status = 'PUBLISHED', deleted_at = NULL,
    background_id = 1,
    content = CONCAT('hot feed ', id)
WHERE id IN (1, 2, 3);

INSERT INTO feeds (
  id, type, author_id, status, title, content, published_at, is_pinned, created_at, target_gender)
SELECT
  @feeds + n, 'OFFICIAL', 1, 'PUBLISHED', CONCAT('notice ', n), CONCAT('official feed ', n),
  @now - INTERVAL n DAY, n <= 2, @now - INTERVAL n DAY, 'ALL'
FROM seed_seq
WHERE n <= @official_feeds;

INSERT INTO feed_images (feed_id, image_id, image_key, thumbnail_key, display_order, created_at)
SELECT f.id, f.id, CONCAT('feeds/', f.id, '/image.webp'), CONCAT('feeds/', f.id, '/thumbnail.webp'), 0, f.created_at
FROM feeds f
WHERE f.type <> 'OFFICIAL' AND f.background_id IS NULL;

INSERT INTO feed_images (feed_id, image_id, image_key, thumbnail_key, display_order, created_at)
SELECT f.id, f.id * 10 + o.k, CONCAT('feeds/', f.id, '/', o.k, '/image.webp'),
       CONCAT('feeds/', f.id, '/', o.k, '/thumbnail.webp'), o.k, f.created_at
FROM feeds f
JOIN seed_k o ON o.k < 3
WHERE f.type = 'OFFICIAL';

INSERT INTO feed_poll_options (feed_id, content, display_order, created_at)
SELECT f.id, CONCAT('option ', o.k + 1), o.k + 1, f.created_at
FROM feeds f
JOIN seed_k o ON o.k < 3
WHERE f.type = 'POLL';

INSERT INTO feed_votes (feed_id, member_id, option_id, created_at)
SELECT f.id, 1 + (f.id * 31 + v.k * 4999) % @members, o.id, f.created_at + INTERVAL 1 HOUR
FROM feeds f
JOIN seed_k v ON v.k < 10
JOIN feed_poll_options o ON o.feed_id = f.id AND o.display_order = 1 + v.k % 3
WHERE f.type = 'POLL';

INSERT IGNORE INTO feed_likes (feed_id, member_id, created_at)
SELECT f.id, 1 + (f.id * 131 + l.k * 9973) % @members, f.created_at + INTERVAL 1 HOUR
FROM feeds f
JOIN seed_k l ON l.k < IF(f.id <= 3, @hot_feed_likes, f.id % 41)
WHERE f.type <> 'OFFICIAL';

INSERT IGNORE INTO feed_likes (feed_id, member_id, created_at)
SELECT 1 + (m.n * 7 + l.k * 7907) % @feeds, m.n, @now - INTERVAL 1 DAY
FROM seed_seq m
JOIN seed_k l ON l.k < @heavy_liker_likes
WHERE m.n <= 10;

INSERT INTO feed_comments (feed_id, author_id, content, status, created_at)
SELECT f.id, 2 + (f.id * 17 + c.k * 7919) % @members, CONCAT('comment ', c.k), 'PUBLISHED',
       f.created_at + INTERVAL (c.k + 1) MINUTE
FROM feeds f
JOIN seed_k c ON c.k < IF(f.id <= 3, @hot_feed_comments, f.id % 11)
WHERE f.type <> 'OFFICIAL' AND f.deleted_at IS NULL;

INSERT INTO feed_comments (feed_id, parent_id, author_id, content, status, created_at)
SELECT feed_id, id, 2 + (id * 13) % @members, 'reply', 'PUBLISHED', created_at + INTERVAL 1 MINUTE
FROM feed_comments
WHERE parent_id IS NULL AND id % 5 = 0;

INSERT INTO feed_counts (feed_id, like_count, comment_count, created_at)
SELECT f.id, COALESCE(l.cnt, 0), COALESCE(c.cnt, 0), @now
FROM feeds f
LEFT JOIN (SELECT feed_id, COUNT(*) cnt FROM feed_likes GROUP BY feed_id) l ON l.feed_id = f.id
LEFT JOIN (SELECT feed_id, COUNT(*) cnt FROM feed_comments GROUP BY feed_id) c ON c.feed_id = f.id;

INSERT INTO feed_vote_counts (option_id, feed_id, vote_count, created_at)
SELECT o.id, o.feed_id, COUNT(v.id), @now
FROM feed_poll_options o
LEFT JOIN feed_votes v ON v.option_id = o.id
GROUP BY o.id, o.feed_id;

INSERT IGNORE INTO feed_blocks (blocker_id, blocked_id, created_at)
SELECT m.n, 1 + (m.n * 13 + b.k * 9973) % @members, @now - INTERVAL 1 DAY
FROM seed_seq m
JOIN seed_k b ON b.k < @heavy_blocker_blocks
WHERE m.n BETWEEN 11 AND 20 AND 1 + (m.n * 13 + b.k * 9973) % @members <> m.n;

INSERT IGNORE INTO feed_blocks (blocker_id, blocked_id, created_at)
SELECT 1 + (n * 7919) % @members, 1 + (n * 104729) % @members, @now - INTERVAL 1 DAY
FROM seed_seq
WHERE n <= @random_blocks AND (n * 7919) % @members <> (n * 104729) % @members;

DROP TABLE seed_seq;
DROP TABLE seed_k;
DROP TABLE seed_member;

SELECT 'member_accounts' AS tbl, COUNT(*) AS cnt FROM member_accounts
UNION ALL SELECT 'feed_authors', COUNT(*) FROM feed_authors
UNION ALL SELECT 'feeds', COUNT(*) FROM feeds
UNION ALL SELECT 'feed_likes', COUNT(*) FROM feed_likes
UNION ALL SELECT 'feed_comments', COUNT(*) FROM feed_comments
UNION ALL SELECT 'feed_votes', COUNT(*) FROM feed_votes
UNION ALL SELECT 'feed_images', COUNT(*) FROM feed_images
UNION ALL SELECT 'feed_blocks', COUNT(*) FROM feed_blocks;
