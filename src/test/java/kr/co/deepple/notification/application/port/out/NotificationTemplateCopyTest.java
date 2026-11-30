package kr.co.deepple.notification.application.port.out;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import kr.co.deepple.common.support.RepositoryTestSupport;
import kr.co.deepple.notification.domain.NotificationTemplate;
import kr.co.deepple.notification.domain.NotificationType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;

class NotificationTemplateCopyTest extends RepositoryTestSupport {

  private static final Map<String, String> PARAMS =
      Map.of("senderName", "민지", "amount", "30", "rejectionReason", "부적절한 사진");

  @Autowired private NotificationTemplateRepository notificationTemplateRepository;

  @ParameterizedTest
  @EnumSource(NotificationType.class)
  @DisplayName("모든 알림 유형의 문구가 있고, 넘긴 값으로 빈칸 없이 만들어진다.")
  void renderEveryTemplateWithoutPlaceholder(NotificationType type) {
    NotificationTemplate template = notificationTemplateRepository.findByType(type).orElseThrow();

    assertThat(template.generateTitle(PARAMS)).isNotBlank().doesNotContain("{");
    assertThat(template.generateBody(PARAMS)).isNotBlank().doesNotContain("{");
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "MATCH_REQUEST | 메시지 | 민지님이 메시지를 보냈어요",
        "MATCH_ACCEPT | 매칭 | 민지님과 매칭됐어요. 대화를 시작해 보세요",
        "MATCH_REJECT | 메시지 | 민지님이 메시지를 거절했어요",
        "PROFILE_EXCHANGE_REQUEST | 프로필 교환 | 민지님이 프로필 교환을 요청했어요",
        "PROFILE_EXCHANGE_ACCEPT | 프로필 교환 | 민지님이 프로필 교환을 수락했어요",
        "LIKE | 좋아요 | 민지님이 좋아요를 보냈어요",
        "HEART_GRANTED | 하트 | 하트 30개를 받았어요",
        "INAPPROPRIATE_PROFILE | 프로필 | 프로필에 수정이 필요한 내용이 있어요",
        "INACTIVITY_REMINDER | 딥플 | 새로운 사람들이 기다리고 있어요",
        "SCREENING_APPROVED | 프로필 심사 | 심사를 통과했어요. 이제 딥플을 이용할 수 있어요",
        "SCREENING_REJECTED | 프로필 심사 | 심사가 반려됐어요. 사유: 부적절한 사진"
      })
  @DisplayName("알림 제목은 기능 이름, 본문은 해요체로 만든다.")
  void renderPoliteCopy(NotificationType type, String expectedTitle, String expectedBody) {
    NotificationTemplate template = notificationTemplateRepository.findByType(type).orElseThrow();

    assertThat(template.generateTitle(PARAMS)).isEqualTo(expectedTitle);
    assertThat(template.generateBody(PARAMS)).isEqualTo(expectedBody);
  }
}
