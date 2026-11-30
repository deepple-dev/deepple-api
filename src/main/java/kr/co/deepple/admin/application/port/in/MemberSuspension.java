package kr.co.deepple.admin.application.port.in;

import java.time.Instant;
import lombok.NonNull;

/**
 * 회원 정지 상태.
 *
 * @param status TEMPORARY(일시 정지)·PERMANENT(영구 정지)
 * @param expireAt 일시 정지가 풀리는 시각. 영구 정지면 null
 */
public record MemberSuspension(@NonNull String status, Instant expireAt) {}
