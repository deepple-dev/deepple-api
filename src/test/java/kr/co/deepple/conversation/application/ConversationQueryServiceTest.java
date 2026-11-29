package kr.co.deepple.conversation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import kr.co.deepple.block.application.port.in.FindBlockedMemberIdsUseCase;
import kr.co.deepple.community.application.port.in.FindProfileExchangeHistoriesUseCase;
import kr.co.deepple.community.application.port.in.ProfileExchangeHistory;
import kr.co.deepple.conversation.application.dto.ConversationDetailView;
import kr.co.deepple.conversation.application.dto.ConversationView;
import kr.co.deepple.datingexam.application.port.in.FindDominantPersonalityTypesUseCase;
import kr.co.deepple.match.application.port.in.FindMatchHistoriesUseCase;
import kr.co.deepple.match.application.port.in.MatchHistory;
import kr.co.deepple.member.application.port.in.FindMemberPreviewsUseCase;
import kr.co.deepple.member.application.port.in.FindMemberSummaryUseCase;
import kr.co.deepple.member.application.port.in.GetMemberDetailUseCase;
import kr.co.deepple.member.application.port.in.MemberPreview;
import kr.co.deepple.member.application.port.in.MemberSummary;
import kr.co.deepple.member.application.port.out.spi.ProfilePhotoVisibilityPolicy;
import kr.co.deepple.profile.application.port.in.CheckProfileAccessUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ConversationQueryServiceTest {

  private static final long ME = 1L;
  private static final long VISIBLE = 2L;
  private static final long HIDDEN = 3L;
  private static final LocalDateTime T0 = LocalDateTime.of(2026, 11, 20, 10, 0);

  @Mock private FindMatchHistoriesUseCase findMatchHistoriesUseCase;
  @Mock private FindProfileExchangeHistoriesUseCase findProfileExchangeHistoriesUseCase;
  @Mock private FindBlockedMemberIdsUseCase findBlockedMemberIdsUseCase;
  @Mock private FindMemberSummaryUseCase findMemberSummaryUseCase;
  @Mock private FindMemberPreviewsUseCase findMemberPreviewsUseCase;
  @Mock private GetMemberDetailUseCase getMemberDetailUseCase;
  @Mock private CheckProfileAccessUseCase checkProfileAccessUseCase;
  @Mock private ProfilePhotoVisibilityPolicy profilePhotoVisibilityPolicy;
  @Mock private FindDominantPersonalityTypesUseCase findDominantPersonalityTypesUseCase;

  @InjectMocks private ConversationQueryService conversationQueryService;

  @Test
  @DisplayName("메시지 목록은 사진 공개 규칙을 통과한 상대만 사진을 주고, 모든 상대에 연애 유형을 준다.")
  void findConversationsHidesPhotoOfCounterpartNotVisible() {
    given(findBlockedMemberIdsUseCase.findBlockRelatedMemberIds(ME)).willReturn(Set.of());
    given(findMatchHistoriesUseCase.findMatchHistoriesOf(ME))
        .willReturn(
            List.of(waitingMatch(10L, VISIBLE, T0), waitingMatch(11L, HIDDEN, T0.plusHours(1))));
    given(findProfileExchangeHistoriesUseCase.findProfileExchangeHistoriesOf(ME))
        .willReturn(List.of());
    given(findMemberSummaryUseCase.findMemberSummaries(anyCollection()))
        .willReturn(Map.of(VISIBLE, summary(VISIBLE), HIDDEN, summary(HIDDEN)));
    given(findMemberPreviewsUseCase.findMemberPreviews(anyCollection()))
        .willReturn(Map.of(VISIBLE, preview(VISIBLE), HIDDEN, preview(HIDDEN)));
    given(profilePhotoVisibilityPolicy.findPhotoVisibleIds(eq(ME), anyCollection()))
        .willReturn(Set.of(VISIBLE));
    given(findDominantPersonalityTypesUseCase.findDominantPersonalityTypes(anyCollection()))
        .willReturn(Map.of(VISIBLE, "DEVOTED_ROMANTIC", HIDDEN, "RATIONAL_CENTRIST"));

    List<ConversationView> views =
        conversationQueryService.findConversations(ME, null).conversations();

    assertThat(views)
        .extracting(
            ConversationView::memberId,
            ConversationView::profileImageUrl,
            ConversationView::personalityType)
        .containsExactlyInAnyOrder(
            tuple(VISIBLE, "https://cdn/" + VISIBLE, "DEVOTED_ROMANTIC"),
            tuple(HIDDEN, null, "RATIONAL_CENTRIST"));
  }

  @Test
  @DisplayName("메시지 상세는 사진 공개 규칙을 통과하지 못하면 사진을 null로 주고, 연애 유형은 그대로 준다.")
  void getConversationHidesPhotoWhenNotVisible() {
    givenConversationWith(HIDDEN);
    given(profilePhotoVisibilityPolicy.isPhotoVisible(ME, HIDDEN)).willReturn(false);

    ConversationDetailView view = conversationQueryService.getConversation(ME, HIDDEN);

    assertThat(view.profileImageUrl()).isNull();
    assertThat(view.nickname()).isEqualTo("닉네임" + HIDDEN);
    assertThat(view.personalityType()).isEqualTo("RATIONAL_CENTRIST");
  }

  @Test
  @DisplayName("메시지 상세는 사진 공개 규칙을 통과하면 사진을 준다.")
  void getConversationShowsPhotoWhenVisible() {
    givenConversationWith(VISIBLE);
    given(profilePhotoVisibilityPolicy.isPhotoVisible(ME, VISIBLE)).willReturn(true);

    ConversationDetailView view = conversationQueryService.getConversation(ME, VISIBLE);

    assertThat(view.profileImageUrl()).isEqualTo("https://cdn/" + VISIBLE);
    assertThat(view.personalityType()).isEqualTo("RATIONAL_CENTRIST");
  }

  private void givenConversationWith(long counterpartId) {
    given(findBlockedMemberIdsUseCase.findBlockRelatedMemberIds(ME)).willReturn(Set.of());
    given(findMemberSummaryUseCase.findMemberSummaries(List.of(counterpartId)))
        .willReturn(Map.of(counterpartId, summary(counterpartId)));
    given(findMatchHistoriesUseCase.findMatchHistoriesBetween(ME, counterpartId))
        .willReturn(List.of(waitingMatch(10L, counterpartId, T0)));
    given(findProfileExchangeHistoriesUseCase.findProfileExchangeHistoryBetween(ME, counterpartId))
        .willReturn(Optional.<ProfileExchangeHistory>empty());
    given(findMemberPreviewsUseCase.findMemberPreviews(List.of(counterpartId)))
        .willReturn(Map.of(counterpartId, preview(counterpartId)));
    given(checkProfileAccessUseCase.canViewProfile(ME, counterpartId)).willReturn(true);
    given(findDominantPersonalityTypesUseCase.findDominantPersonalityTypes(List.of(counterpartId)))
        .willReturn(Map.of(counterpartId, "RATIONAL_CENTRIST"));
  }

  private static MatchHistory waitingMatch(long id, long counterpartId, LocalDateTime at) {
    return new MatchHistory(
        id,
        ME,
        counterpartId,
        "안녕하세요",
        null,
        "WAITING",
        "PHONE_NUMBER",
        null,
        at,
        null,
        null,
        null);
  }

  private static MemberSummary summary(long memberId) {
    return new MemberSummary(
        memberId, "닉네임" + memberId, "FEMALE", 30, "SEOUL", null, "GOLD", "ACTIVE", false, true);
  }

  private static MemberPreview preview(long memberId) {
    return new MemberPreview(
        memberId, "닉네임" + memberId, "https://cdn/" + memberId, "SEOUL", 1995, "FEMALE");
  }
}
