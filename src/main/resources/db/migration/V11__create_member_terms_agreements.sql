-- 회원별 약관 동의 기록. 약관 종류마다 한 행을 두고 다시 동의하면 버전·동의 시각을 갱신한다.
-- 회원 행이 지워져도 남는다(FK 없음).
CREATE TABLE `member_terms_agreements` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `member_id` bigint NOT NULL,
  `type` varchar(50) NOT NULL,
  `version` varchar(50) NOT NULL,
  `agreed` bit(1) NOT NULL,
  `agreed_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_member_terms_agreements_member_id_type` (`member_id`, `type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
