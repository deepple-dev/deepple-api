package kr.co.deepple.member.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDateTime;
import kr.co.deepple.auth.application.port.out.TokenProvider;
import kr.co.deepple.common.enums.Role;
import kr.co.deepple.common.support.IntegrationTestSupport;
import kr.co.deepple.member.application.port.out.MemberRepository;
import kr.co.deepple.member.application.port.out.MemberTermsAgreementRepository;
import kr.co.deepple.member.domain.ActivityStatus;
import kr.co.deepple.member.domain.Member;
import kr.co.deepple.member.domain.MemberTermsAgreement;
import kr.co.deepple.member.domain.TermsType;
import kr.co.deepple.member.fixture.MemberFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

class MemberTermsAgreementIntegrationTest extends IntegrationTestSupport {

  private static final String BOTH_AGREED =
      """
      {"agreements":[
        {"type":"TERMS_OF_SERVICE","version":"2026-11-28","agreed":true},
        {"type":"PRIVACY_POLICY","version":"2026-11-28","agreed":true}
      ]}
      """;

  @Autowired private MockMvcTester mockMvc;

  @Autowired private TokenProvider tokenProvider;

  @Autowired private MemberRepository memberRepository;

  @Autowired private MemberTermsAgreementRepository memberTermsAgreementRepository;

  private Member member;

  @BeforeEach
  void setUp() {
    member =
        memberRepository.save(
            MemberFixture.builder().activityStatus(ActivityStatus.INITIAL).noProfile().build());
  }

  @Test
  @DisplayName("약관 동의 기록이 없는 회원은 필수 약관에 동의하지 않은 것으로 응답한다.")
  void respondNotAgreedForMemberWithoutRecord() {
    MvcTestResult result = get();

    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.requiredAgreed").isEqualTo(false);
    assertThat(result).bodyJson().extractingPath("$.agreements.length()").isEqualTo(2);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.agreements[0].type")
        .isEqualTo("TERMS_OF_SERVICE");
    assertThat(result).bodyJson().extractingPath("$.agreements[0].required").isEqualTo(true);
    assertThat(result).bodyJson().extractingPath("$.agreements[0].agreed").isEqualTo(false);
    assertThat(result).bodyJson().extractingPath("$.agreements[0].version").isNull();
    assertThat(result).bodyJson().extractingPath("$.agreements[0].agreedAt").isNull();
  }

  @Test
  @DisplayName("필수 약관에 모두 동의하면 버전과 동의 시각을 저장하고 필수 약관 동의 여부가 true가 된다.")
  void agreeAllRequiredTerms() {
    MvcTestResult putResult = put(BOTH_AGREED);

    assertThat(putResult).hasStatus(HttpStatus.NO_CONTENT);
    MvcTestResult result = get();
    assertThat(result).bodyJson().extractingPath("$.requiredAgreed").isEqualTo(true);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.agreements[1].type")
        .isEqualTo("PRIVACY_POLICY");
    assertThat(result).bodyJson().extractingPath("$.agreements[1].agreed").isEqualTo(true);
    assertThat(result).bodyJson().extractingPath("$.agreements[1].version").isEqualTo("2026-11-28");
    assertThat(result).bodyJson().extractingPath("$.agreements[1].agreedAt").isNotNull();
  }

  @Test
  @DisplayName("필수 약관 중 하나만 보내도 저장하고, 필수 약관 동의 여부는 false로 응답한다.")
  void agreePartially() {
    MvcTestResult putResult =
        put(
            """
            {"agreements":[{"type":"TERMS_OF_SERVICE","version":"2026-11-28","agreed":true}]}
            """);

    assertThat(putResult).hasStatus(HttpStatus.NO_CONTENT);
    MvcTestResult result = get();
    assertThat(result).bodyJson().extractingPath("$.requiredAgreed").isEqualTo(false);
    assertThat(result).bodyJson().extractingPath("$.agreements[0].agreed").isEqualTo(true);
    assertThat(result).bodyJson().extractingPath("$.agreements[1].agreed").isEqualTo(false);
  }

  @Test
  @DisplayName("같은 요청을 다시 보내도 약관 종류마다 한 행만 두고 처음 동의한 시각을 유지한다.")
  void agreeIdempotently() {
    put(BOTH_AGREED);
    LocalDateTime firstAgreedAt = findAgreement(TermsType.TERMS_OF_SERVICE).getAgreedAt();

    MvcTestResult putResult = put(BOTH_AGREED);

    assertThat(putResult).hasStatus(HttpStatus.NO_CONTENT);
    assertThat(memberTermsAgreementRepository.findByMemberId(member.getId())).hasSize(2);
    assertThat(findAgreement(TermsType.TERMS_OF_SERVICE).getAgreedAt()).isEqualTo(firstAgreedAt);
  }

  @Test
  @DisplayName("알 수 없는 약관 종류를 보내면 400으로 응답하고 아무것도 저장하지 않는다.")
  void rejectUnknownType() {
    MvcTestResult result =
        put(
            """
            {"agreements":[
              {"type":"TERMS_OF_SERVICE","version":"2026-11-28","agreed":true},
              {"type":"UNKNOWN","version":"2026-11-28","agreed":true}
            ]}
            """);

    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("INVALID_TERMS_TYPE");
    assertThat(memberTermsAgreementRepository.findByMemberId(member.getId())).isEmpty();
  }

  @Test
  @DisplayName("약관 동의 목록이 비어 있으면 400으로 응답한다.")
  void rejectEmptyAgreements() {
    MvcTestResult result = put("{\"agreements\":[]}");

    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
  }

  @Test
  @DisplayName("약관 동의 항목이 null이거나 버전·동의 여부가 없으면 400으로 응답한다.")
  void rejectInvalidItems() {
    assertThat(put("{\"agreements\":[null]}")).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(put("{\"agreements\":[{\"type\":\"TERMS_OF_SERVICE\",\"agreed\":true}]}"))
        .hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(put("{\"agreements\":[{\"type\":\"TERMS_OF_SERVICE\",\"version\":\"2026-11-28\"}]}"))
        .hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(memberTermsAgreementRepository.findByMemberId(member.getId())).isEmpty();
  }

  @Test
  @DisplayName("같은 약관 종류를 한 번에 여러 번 보내면 400으로 응답한다.")
  void rejectDuplicateType() {
    MvcTestResult result =
        put(
            """
            {"agreements":[
              {"type":"TERMS_OF_SERVICE","version":"2026-11-28","agreed":true},
              {"type":"TERMS_OF_SERVICE","version":"2026-11-28","agreed":false}
            ]}
            """);

    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("DUPLICATE_TERMS_TYPE");
  }

  @Test
  @DisplayName("동의를 철회하면 동의 시각을 비우고 필수 약관 동의 여부가 false가 된다.")
  void disagreeAfterAgree() {
    put(BOTH_AGREED);

    put(
        """
        {"agreements":[{"type":"PRIVACY_POLICY","version":"2026-11-28","agreed":false}]}
        """);

    MvcTestResult result = get();
    assertThat(result).bodyJson().extractingPath("$.requiredAgreed").isEqualTo(false);
    assertThat(result).bodyJson().extractingPath("$.agreements[1].agreed").isEqualTo(false);
    assertThat(result).bodyJson().extractingPath("$.agreements[1].agreedAt").isNull();
  }

  private MemberTermsAgreement findAgreement(TermsType type) {
    return memberTermsAgreementRepository.findByMemberId(member.getId()).stream()
        .filter(agreement -> agreement.getType() == type)
        .findFirst()
        .orElseThrow();
  }

  private MvcTestResult put(String body) {
    return mockMvc
        .put()
        .uri("/member/terms-agreements")
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken())
        .contentType(MediaType.APPLICATION_JSON)
        .content(body)
        .exchange();
  }

  private MvcTestResult get() {
    return mockMvc
        .get()
        .uri("/member/terms-agreements")
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken())
        .exchange();
  }

  private String accessToken() {
    return tokenProvider.createAccessToken(member.getId(), Role.MEMBER, Instant.now());
  }
}
