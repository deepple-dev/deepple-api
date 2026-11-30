package kr.co.deepple.feed.application.port.out;

import java.time.LocalDate;
import java.util.Set;
import kr.co.deepple.feed.domain.FeedStatus;
import kr.co.deepple.feed.domain.OfficialFeed;
import kr.co.deepple.feed.domain.UserFeed;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AdminFeedQueryRepository {

  /** authorMemberIds(작성자 회원 ID)가 null이면 작성자로 거르지 않는다. 날짜는 등록일 기준이고 양 끝을 포함한다. */
  Page<UserFeed> findUserFeeds(
      FeedStatus status,
      Set<Long> authorMemberIds,
      LocalDate createdDateGoe,
      LocalDate createdDateLoe,
      Pageable pageable);

  /** 날짜는 등록일 기준이고 양 끝을 포함한다. */
  Page<OfficialFeed> findOfficialFeeds(
      FeedStatus status, LocalDate createdDateGoe, LocalDate createdDateLoe, Pageable pageable);
}
