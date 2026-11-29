-- 관리자(공식) 피드 공개 대상을 등급 대신 성별로 제한한다. 기존 피드는 모두 전체 공개(ALL)로 둔다.
ALTER TABLE `feeds` ADD COLUMN `target_gender` varchar(50) NOT NULL DEFAULT 'ALL';

-- 등급 대상 제한을 없앤다. 배포 중 이전 버전 서버도 빈 목록을 모든 등급 공개로 읽는다.
-- 이전 버전 서버가 모두 내려간 뒤 다음 마이그레이션에서 테이블을 지운다.
DELETE FROM `feed_target_grades`;
