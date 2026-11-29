package kr.co.deepple.common.fixture;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.function.Supplier;
import java.util.stream.Stream;
import kr.co.deepple.admin.fixture.ScreeningFixture;
import kr.co.deepple.admin.fixture.SuspensionFixture;
import kr.co.deepple.admin.fixture.WarningFixture;
import kr.co.deepple.auth.fixture.AdminFixture;
import kr.co.deepple.auth.fixture.MemberAccountFixture;
import kr.co.deepple.auth.fixture.MemberWithdrawalFixture;
import kr.co.deepple.block.fixture.BlockFixture;
import kr.co.deepple.common.support.RepositoryTestSupport;
import kr.co.deepple.community.fixture.ProfileExchangeFixture;
import kr.co.deepple.community.fixture.SelfIntroductionFixture;
import kr.co.deepple.datingexam.fixture.DatingExamAnswerFixture;
import kr.co.deepple.datingexam.fixture.DatingExamQuestionFixture;
import kr.co.deepple.datingexam.fixture.DatingExamSubjectFixture;
import kr.co.deepple.datingexam.fixture.DatingExamSubmitFixture;
import kr.co.deepple.datingexam.fixture.DatingExamSubmitResultFixture;
import kr.co.deepple.feed.fixture.FeedAuthorFixture;
import kr.co.deepple.feed.fixture.FeedBackgroundFixture;
import kr.co.deepple.feed.fixture.FeedBlockFixture;
import kr.co.deepple.feed.fixture.FeedCommentFixture;
import kr.co.deepple.feed.fixture.FeedCountFixture;
import kr.co.deepple.feed.fixture.FeedLikeFixture;
import kr.co.deepple.feed.fixture.FeedVoteCountFixture;
import kr.co.deepple.feed.fixture.FeedVoteFixture;
import kr.co.deepple.feed.fixture.OfficialFeedFixture;
import kr.co.deepple.feed.fixture.PollFeedFixture;
import kr.co.deepple.feed.fixture.TextFeedFixture;
import kr.co.deepple.heart.fixture.HeartMemberFixture;
import kr.co.deepple.heart.fixture.HeartTransactionFixture;
import kr.co.deepple.heart.fixture.HeartUsagePolicyFixture;
import kr.co.deepple.heart.fixture.MemberHeartBalanceFixture;
import kr.co.deepple.image.fixture.ImageFixture;
import kr.co.deepple.interview.fixture.InterviewAnswerFixture;
import kr.co.deepple.interview.fixture.InterviewQuestionFixture;
import kr.co.deepple.like.fixture.LikeFixture;
import kr.co.deepple.match.fixture.MatchFixture;
import kr.co.deepple.member.fixture.MemberFixture;
import kr.co.deepple.member.fixture.MemberTermsAgreementFixture;
import kr.co.deepple.member.fixture.ProfileImageFixture;
import kr.co.deepple.mission.fixture.MemberMissionFixture;
import kr.co.deepple.mission.fixture.MissionFixture;
import kr.co.deepple.notification.fixture.DeviceRegistrationFixture;
import kr.co.deepple.notification.fixture.NotificationFixture;
import kr.co.deepple.notification.fixture.NotificationPreferenceFixture;
import kr.co.deepple.notification.fixture.NotificationTemplateFixture;
import kr.co.deepple.payment.fixture.HeartPurchaseOptionFixture;
import kr.co.deepple.payment.fixture.OrderFixture;
import kr.co.deepple.payment.fixture.RefundFixture;
import kr.co.deepple.recommendation.fixture.MemberIdealFixture;
import kr.co.deepple.recommendation.fixture.MemberIntroductionFixture;
import kr.co.deepple.report.fixture.ReportFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

@DisplayName("fixture 기본값 저장 테스트")
class FixturePersistenceTest extends RepositoryTestSupport {

  @Autowired private TestEntityManager entityManager;

  static Stream<Arguments> fixtures() {
    return Stream.of(
        arguments("Admin", (Supplier<Object>) () -> AdminFixture.builder().build()),
        arguments("MemberAccount", (Supplier<Object>) () -> MemberAccountFixture.builder().build()),
        arguments(
            "MemberWithdrawal", (Supplier<Object>) () -> MemberWithdrawalFixture.builder().build()),
        arguments("Screening", (Supplier<Object>) () -> ScreeningFixture.builder().build()),
        arguments("Suspension", (Supplier<Object>) () -> SuspensionFixture.builder().build()),
        arguments("Warning", (Supplier<Object>) () -> WarningFixture.builder().build()),
        arguments("Block", (Supplier<Object>) () -> BlockFixture.builder().build()),
        arguments(
            "ProfileExchange", (Supplier<Object>) () -> ProfileExchangeFixture.builder().build()),
        arguments(
            "SelfIntroduction", (Supplier<Object>) () -> SelfIntroductionFixture.builder().build()),
        arguments(
            "DatingExamAnswer", (Supplier<Object>) () -> DatingExamAnswerFixture.builder().build()),
        arguments(
            "DatingExamQuestion",
            (Supplier<Object>) () -> DatingExamQuestionFixture.builder().build()),
        arguments(
            "DatingExamSubject",
            (Supplier<Object>) () -> DatingExamSubjectFixture.builder().build()),
        arguments(
            "DatingExamSubmit", (Supplier<Object>) () -> DatingExamSubmitFixture.builder().build()),
        arguments(
            "DatingExamSubmitResult",
            (Supplier<Object>) () -> DatingExamSubmitResultFixture.builder().build()),
        arguments(
            "HeartTransaction", (Supplier<Object>) () -> HeartTransactionFixture.builder().build()),
        arguments(
            "HeartUsagePolicy", (Supplier<Object>) () -> HeartUsagePolicyFixture.builder().build()),
        arguments(
            "MemberHeartBalance",
            (Supplier<Object>) () -> MemberHeartBalanceFixture.builder().build()),
        arguments("HeartMember", (Supplier<Object>) () -> HeartMemberFixture.builder().build()),
        arguments("Image", (Supplier<Object>) () -> ImageFixture.builder().build()),
        arguments("FeedAuthor", (Supplier<Object>) () -> FeedAuthorFixture.builder().build()),
        arguments(
            "FeedBackground", (Supplier<Object>) () -> FeedBackgroundFixture.builder().build()),
        arguments("FeedBlock", (Supplier<Object>) () -> FeedBlockFixture.builder().build()),
        arguments("FeedComment", (Supplier<Object>) () -> FeedCommentFixture.builder().build()),
        arguments("FeedLike", (Supplier<Object>) () -> FeedLikeFixture.builder().build()),
        arguments("FeedCount", (Supplier<Object>) () -> FeedCountFixture.builder().build()),
        arguments("FeedVote", (Supplier<Object>) () -> FeedVoteFixture.builder().build()),
        arguments("FeedVoteCount", (Supplier<Object>) () -> FeedVoteCountFixture.builder().build()),
        arguments("TextFeed", (Supplier<Object>) () -> TextFeedFixture.builder().build()),
        arguments("PollFeed", (Supplier<Object>) () -> PollFeedFixture.builder().build()),
        arguments("OfficialFeed", (Supplier<Object>) () -> OfficialFeedFixture.builder().build()),
        arguments(
            "InterviewAnswer", (Supplier<Object>) () -> InterviewAnswerFixture.builder().build()),
        arguments(
            "InterviewQuestion",
            (Supplier<Object>) () -> InterviewQuestionFixture.builder().build()),
        arguments("Like", (Supplier<Object>) () -> LikeFixture.builder().build()),
        arguments("Match", (Supplier<Object>) () -> MatchFixture.builder().build()),
        arguments("Member", (Supplier<Object>) () -> MemberFixture.builder().build()),
        arguments("MemberIdeal", (Supplier<Object>) () -> MemberIdealFixture.builder().build()),
        arguments(
            "MemberIntroduction",
            (Supplier<Object>) () -> MemberIntroductionFixture.builder().build()),
        arguments("ProfileImage", (Supplier<Object>) () -> ProfileImageFixture.builder().build()),
        arguments(
            "MemberTermsAgreement",
            (Supplier<Object>) () -> MemberTermsAgreementFixture.builder().build()),
        arguments("Mission", (Supplier<Object>) () -> MissionFixture.builder().build()),
        arguments("MemberMission", (Supplier<Object>) () -> MemberMissionFixture.builder().build()),
        arguments(
            "DeviceRegistration",
            (Supplier<Object>) () -> DeviceRegistrationFixture.builder().build()),
        arguments("Notification", (Supplier<Object>) () -> NotificationFixture.builder().build()),
        arguments(
            "NotificationPreference",
            (Supplier<Object>) () -> NotificationPreferenceFixture.builder().build()),
        arguments(
            "NotificationTemplate",
            (Supplier<Object>) () -> NotificationTemplateFixture.builder().build()),
        arguments(
            "HeartPurchaseOption",
            (Supplier<Object>) () -> HeartPurchaseOptionFixture.builder().build()),
        arguments("Order", (Supplier<Object>) () -> OrderFixture.builder().build()),
        arguments("Refund", (Supplier<Object>) () -> RefundFixture.builder().build()),
        arguments("Report", (Supplier<Object>) () -> ReportFixture.builder().build()));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("fixtures")
  @DisplayName("기본값으로 만든 엔티티를 저장할 수 있다")
  void persistDefault(String name, Supplier<Object> fixture) {
    Object entity = fixture.get();

    assertThatCode(() -> entityManager.persistAndFlush(entity)).doesNotThrowAnyException();
  }
}
