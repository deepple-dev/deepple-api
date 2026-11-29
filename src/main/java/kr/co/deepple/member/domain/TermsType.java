package kr.co.deepple.member.domain;

import java.util.Arrays;
import java.util.List;
import kr.co.deepple.common.exception.DeeppleException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum TermsType {
  TERMS_OF_SERVICE(true),
  PRIVACY_POLICY(true);

  private final boolean required;

  public static TermsType from(String value) {
    try {
      return TermsType.valueOf(value);
    } catch (IllegalArgumentException | NullPointerException e) {
      throw new DeeppleException(MemberErrorCode.INVALID_TERMS_TYPE, "value=" + value, e);
    }
  }

  public static List<TermsType> requiredTypes() {
    return Arrays.stream(values()).filter(TermsType::isRequired).toList();
  }
}
