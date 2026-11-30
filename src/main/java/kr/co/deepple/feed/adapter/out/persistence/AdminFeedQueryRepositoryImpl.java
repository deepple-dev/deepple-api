package kr.co.deepple.feed.adapter.out.persistence;

import static kr.co.deepple.feed.domain.QFeedAuthor.feedAuthor;
import static kr.co.deepple.feed.domain.QOfficialFeed.officialFeed;
import static kr.co.deepple.feed.domain.QUserFeed.userFeed;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.DateTimePath;
import com.querydsl.core.types.dsl.EnumPath;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import kr.co.deepple.feed.application.port.out.AdminFeedQueryRepository;
import kr.co.deepple.feed.domain.FeedStatus;
import kr.co.deepple.feed.domain.OfficialFeed;
import kr.co.deepple.feed.domain.UserFeed;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AdminFeedQueryRepositoryImpl implements AdminFeedQueryRepository {

  private final JPAQueryFactory queryFactory;

  @Override
  public Page<UserFeed> findUserFeeds(
      FeedStatus status,
      Set<Long> authorMemberIds,
      LocalDate createdDateGoe,
      LocalDate createdDateLoe,
      Pageable pageable) {
    if (authorMemberIds != null && authorMemberIds.isEmpty()) {
      return new PageImpl<>(List.of(), pageable, 0);
    }
    BooleanExpression[] conditions = {
      userFeed.deletedAt.isNull(),
      statusEq(userFeed.status, status),
      authorMemberIdIn(authorMemberIds),
      createdAtGoe(userFeed.createdAt, createdDateGoe),
      createdAtLoe(userFeed.createdAt, createdDateLoe)
    };
    List<UserFeed> feeds =
        queryFactory
            .selectFrom(userFeed)
            .where(conditions)
            .orderBy(userFeed.id.desc())
            .offset(pageable.getOffset())
            .limit(pageable.getPageSize())
            .fetch();
    long totalCount =
        queryFactory.select(userFeed.count()).from(userFeed).where(conditions).fetchOne();
    return new PageImpl<>(feeds, pageable, totalCount);
  }

  @Override
  public Page<OfficialFeed> findOfficialFeeds(
      FeedStatus status, LocalDate createdDateGoe, LocalDate createdDateLoe, Pageable pageable) {
    BooleanExpression[] conditions = {
      officialFeed.deletedAt.isNull(),
      statusEq(officialFeed.status, status),
      createdAtGoe(officialFeed.createdAt, createdDateGoe),
      createdAtLoe(officialFeed.createdAt, createdDateLoe)
    };
    List<OfficialFeed> feeds =
        queryFactory
            .selectFrom(officialFeed)
            .where(conditions)
            .orderBy(officialFeed.id.desc())
            .offset(pageable.getOffset())
            .limit(pageable.getPageSize())
            .fetch();
    long totalCount =
        queryFactory.select(officialFeed.count()).from(officialFeed).where(conditions).fetchOne();
    return new PageImpl<>(feeds, pageable, totalCount);
  }

  // 피드의 authorId는 feed_authors의 ID라서 회원 ID로 작성자를 찾아 거른다.
  private BooleanExpression authorMemberIdIn(Set<Long> memberIds) {
    if (memberIds == null) {
      return null;
    }
    return userFeed.authorId.in(
        JPAExpressions.select(feedAuthor.id)
            .from(feedAuthor)
            .where(feedAuthor.memberId.in(memberIds)));
  }

  private BooleanExpression createdAtGoe(DateTimePath<LocalDateTime> path, LocalDate date) {
    return date != null ? path.goe(date.atStartOfDay()) : null;
  }

  // 끝 날짜 하루 전체를 넣는다.
  private BooleanExpression createdAtLoe(DateTimePath<LocalDateTime> path, LocalDate date) {
    return date != null ? path.lt(date.plusDays(1).atStartOfDay()) : null;
  }

  private BooleanExpression statusEq(EnumPath<FeedStatus> path, FeedStatus status) {
    return status != null ? path.eq(status) : null;
  }
}
