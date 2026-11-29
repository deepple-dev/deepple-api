package kr.co.deepple.feed.domain;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.NonNull;

/** 홈 피드 목록을 나누는 단위. 같은 등급·성별의 회원은 같은 홈 피드 목록을 본다. */
public record FeedAudience(@NonNull String grade, @NonNull String gender) {

  public static final Set<String> GRADES = Set.of("DIAMOND", "GOLD", "SILVER");
  public static final Set<String> GENDERS = Set.of("MALE", "FEMALE");
  public static final Set<FeedAudience> ALL = of(GRADES, GENDERS);

  public static Optional<FeedAudience> of(FeedAuthor viewer) {
    if (viewer.getGrade() == null
        || viewer.getGender() == null
        || !GENDERS.contains(viewer.getGender())) {
      return Optional.empty();
    }
    return Optional.of(new FeedAudience(viewer.getGrade(), viewer.getGender()));
  }

  public static Set<FeedAudience> of(Set<String> grades, Set<String> genders) {
    return grades.stream()
        .flatMap(grade -> genders.stream().map(gender -> new FeedAudience(grade, gender)))
        .collect(Collectors.toUnmodifiableSet());
  }
}
