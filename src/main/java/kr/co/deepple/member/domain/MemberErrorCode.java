package kr.co.deepple.member.domain;

import kr.co.deepple.common.exception.ErrorCode;
import kr.co.deepple.common.exception.ErrorType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum MemberErrorCode implements ErrorCode {
  MEMBER_NOT_FOUND(ErrorType.NOT_FOUND, "회원을 찾을 수 없습니다."),
  INVALID_ACTIVITY_STATUS_CHANGE(ErrorType.FAILED_PRECONDITION, "현재 회원 상태에서는 변경할 수 없습니다."),
  PHONE_NUMBER_ALREADY_EXISTS(ErrorType.ALREADY_EXISTS, "이미 사용 중인 전화번호입니다."),
  KAKAO_ID_ALREADY_EXISTS(ErrorType.ALREADY_EXISTS, "이미 사용 중인 카카오 아이디입니다."),
  CONTACT_TYPE_SETTING_NEEDED(ErrorType.FAILED_PRECONDITION, "연락 수단 설정이 필요합니다."),
  INVALID_PHONE_NUMBER(ErrorType.INVALID_ARGUMENT, "유효하지 않은 전화번호 형식입니다."),
  INVALID_KAKAO_ID(ErrorType.INVALID_ARGUMENT, "유효하지 않은 카카오 아이디입니다."),
  INVALID_NICKNAME(ErrorType.INVALID_ARGUMENT, "유효하지 않은 닉네임입니다."),
  INVALID_YEAR_OF_BIRTH(ErrorType.INVALID_ARGUMENT, "19세 이상 45세 이하만 가입할 수 있습니다."),
  INVALID_HEIGHT(ErrorType.INVALID_ARGUMENT, "키는 130cm 이상 220cm 이하만 입력할 수 있습니다."),
  HOBBY_COUNT_EXCEEDED(ErrorType.INVALID_ARGUMENT, "취미는 3개까지 선택할 수 있습니다."),
  INVALID_PROFILE_OPTION(ErrorType.INVALID_ARGUMENT, "유효하지 않은 프로필 선택 값입니다."),
  INVALID_GRADE(ErrorType.INVALID_ARGUMENT, "유효하지 않은 회원 등급입니다."),
  PROFILE_IMAGE_COUNT_EXCEEDED(ErrorType.INVALID_ARGUMENT, "프로필 이미지는 6개까지 등록할 수 있습니다."),
  INVALID_PROFILE_IMAGE_ORDER(ErrorType.INVALID_ARGUMENT, "유효하지 않은 프로필 이미지 순서입니다."),
  DUPLICATE_PROFILE_IMAGE(ErrorType.INVALID_ARGUMENT, "같은 사진을 여러 번 등록할 수 없습니다."),
  INVALID_TERMS_TYPE(ErrorType.INVALID_ARGUMENT, "유효하지 않은 약관 종류입니다."),
  DUPLICATE_TERMS_TYPE(ErrorType.INVALID_ARGUMENT, "같은 약관을 한 번에 여러 번 보낼 수 없습니다.");

  private final ErrorType type;
  private final String message;
}
