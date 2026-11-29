package kr.co.deepple.feed.domain;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public enum FeedTargetGender {
  ALL,
  MALE,
  FEMALE;

  /** 보는 사람 성별에 보이는 공개 대상. 성별을 모르면 전체 공개만 보인다. */
  public static Set<FeedTargetGender> visibleTo(String viewerGender) {
    return Arrays.stream(values())
        .filter(targetGender -> targetGender.includes(viewerGender))
        .collect(Collectors.toUnmodifiableSet());
  }

  public boolean includes(String viewerGender) {
    return this == ALL || name().equals(viewerGender);
  }

  public Set<String> genders() {
    if (this == ALL) {
      return FeedAudience.GENDERS;
    }
    return Set.of(name());
  }
}
