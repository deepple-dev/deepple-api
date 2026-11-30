-- 사람에게 보내는 하트를 '좋아요' 대신 '호감'으로 불러요(앱과 같은 용어).
-- 게시물의 좋아요는 그대로예요.

-- 앞으로 보낼 푸시·알림 문구
UPDATE `notification_templates`
SET `title_template` = '호감', `body_template` = '{senderName}님이 호감을 보냈어요'
WHERE `type` = 'LIKE';

-- 이미 받은 알림 목록도 같은 문구로(이름은 그대로 두고 뒷부분만 바꿔요)
UPDATE `notifications`
SET `title` = '호감', `body` = REPLACE(`body`, '님이 내 프로필을 좋아해요', '님이 호감을 보냈어요')
WHERE `type` = 'LIKE';

-- 하트 내역의 미션 보상 줄
UPDATE `heart_transactions`
SET `content` = '오늘의 호감 보내기 완료'
WHERE `content` = '오늘의 좋아요 보내기 완료';
