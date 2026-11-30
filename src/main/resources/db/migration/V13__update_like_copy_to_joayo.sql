-- 사람에게 보내는 하트를 다시 '좋아요'로 불러요(V12의 '호감'을 되돌림, 앱과 같은 용어).
-- 본문은 토스트와 같은 '좋아요를 보냈어요'로 맞춰요.

UPDATE `notification_templates`
SET `title_template` = '좋아요', `body_template` = '{senderName}님이 좋아요를 보냈어요'
WHERE `type` = 'LIKE';

UPDATE `notifications`
SET `title` = '좋아요', `body` = REPLACE(`body`, '님이 호감을 보냈어요', '님이 좋아요를 보냈어요')
WHERE `type` = 'LIKE';

UPDATE `notifications`
SET `body` = REPLACE(`body`, '님이 내 프로필을 좋아해요', '님이 좋아요를 보냈어요')
WHERE `type` = 'LIKE';

UPDATE `heart_transactions`
SET `content` = '오늘의 좋아요 보내기 완료'
WHERE `content` = '오늘의 호감 보내기 완료';
