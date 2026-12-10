package com.ssafy.bidalarm.match.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.match.domain.ScoredBidNotice;
import com.ssafy.bidalarm.match.dto.RecommendedBidResponse;
import com.ssafy.bidalarm.match.dto.RecommendedBidResult;
import com.ssafy.bidalarm.match.dto.RecommendedBidSummary;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

/** FR-MATCH-01.4 응답 조립 (공고만) */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecommendedBidServiceTest {

  private static final AuthMember REPRESENTATIVE = new AuthMember(1L, 10L, "REPRESENTATIVE");
  private static final AuthMember STAFF = new AuthMember(2L, 10L, "STAFF");
  private static final CompanyConditions AI_CONDITIONS =
      new CompanyConditions(List.of("AI"), List.of(), null, null, List.of(), false);

  @Mock CompanyConditionService companyConditionService;
  @Mock RecommendedBidReader recommendedBidReader;
  @Mock CollectLogMapper collectLogMapper;

  @InjectMocks RecommendedBidService service;

  @BeforeEach
  void 기본값_AI조건과_빈_결과_기준시각_없음() {
    given(companyConditionService.getConditions(1L)).willReturn(AI_CONDITIONS);
    given(companyConditionService.getConditions(2L)).willReturn(AI_CONDITIONS);
    given(recommendedBidReader.read(any(), anyInt(), anyInt()))
        .willReturn(new RecommendedBidResult(0, 0, List.of()));
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.empty());
  }

  private ScoredBidNotice notice(String no, String awardMethodCode, int score) {
    ScoredBidNotice n = new ScoredBidNotice();
    ReflectionTestUtils.setField(n, "bidNo", no);
    ReflectionTestUtils.setField(n, "bidOrd", "000");
    ReflectionTestUtils.setField(n, "title", "제목-" + no);
    ReflectionTestUtils.setField(n, "demandAgencyName", "기관-" + no);
    ReflectionTestUtils.setField(n, "estimatedPrice", 1000L);
    ReflectionTestUtils.setField(n, "budgetAmount", 2000L);
    ReflectionTestUtils.setField(n, "closeAt", LocalDateTime.of(2026, 12, 10, 10, 0));
    ReflectionTestUtils.setField(n, "noticeKind", "일반");
    ReflectionTestUtils.setField(n, "awardMethodCode", awardMethodCode);
    n.setScore(score);
    return n;
  }

  private RecommendedBidResponse recommendTwoCards() {
    ScoredBidNotice a = notice("A", "낙030005", 2);
    ScoredBidNotice b = notice("B", "낙010001", 0);
    given(recommendedBidReader.read(AI_CONDITIONS, 2, 10))
        .willReturn(new RecommendedBidResult(25, 0, List.of(a, b)));
    return service.recommend(REPRESENTATIVE, 2, 10);
  }

  @Test
  @DisplayName("1. 조회 결과가 items·page·size·totalCount로 조립된다")
  void 조회_결과가_응답으로_조립된다() {
    RecommendedBidResponse res = recommendTwoCards();

    assertThat(res.items())
        .containsExactly(
            new RecommendedBidSummary(
                "A",
                "000",
                "제목-A",
                "기관-A",
                1000L,
                2000L,
                LocalDateTime.of(2026, 12, 10, 10, 0),
                "일반",
                true,
                false,
                2,
                List.of(),
                null),
            new RecommendedBidSummary(
                "B",
                "000",
                "제목-B",
                "기관-B",
                1000L,
                2000L,
                LocalDateTime.of(2026, 12, 10, 10, 0),
                "일반",
                false,
                false,
                0,
                List.of(),
                null));
    assertThat(res.page()).isEqualTo(2);
    assertThat(res.size()).isEqualTo(10);
    assertThat(res.totalCount()).isEqualTo(25);
    verify(recommendedBidReader).read(AI_CONDITIONS, 2, 10);
  }

  @Test
  @DisplayName("2. 카드 JSON 키가 정확히 정해진 13개다")
  void 카드_JSON_키가_정해진_이름이다() {
    RecommendedBidResponse res = recommendTwoCards();

    JsonNode json = new ObjectMapper().findAndRegisterModules().valueToTree(res.items().get(0));

    List<String> names = new ArrayList<>();
    json.fieldNames().forEachRemaining(names::add);
    assertThat(names)
        .containsExactlyInAnyOrder(
            "bidNoticeNo",
            "bidNoticeOrd",
            "title",
            "demandAgencyName",
            "estimatedPrice",
            "budgetAmount",
            "closeAt",
            "noticeKind",
            "isNegotiation",
            "watched",
            "score",
            "matchedKeywords",
            "matchedCategory");
  }

  @Test
  @DisplayName("3-1. 마지막 수집 성공 시각이 collectedAt이 된다")
  void 수집_기록이_있으면_collectedAt이_그_시각이다() {
    LocalDateTime end = LocalDateTime.of(2026, 12, 2, 8, 0);
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.of(end));

    RecommendedBidResponse res = service.recommend(REPRESENTATIVE, 1, 20);

    assertThat(res.collectedAt()).isEqualTo(end);
  }

  @Test
  @DisplayName("3-2. 수집 기록이 없으면 collectedAt이 null이고 목록은 정상이다")
  void 수집_기록이_없으면_collectedAt이_null이다() {
    given(recommendedBidReader.read(AI_CONDITIONS, 1, 20))
        .willReturn(new RecommendedBidResult(1, 0, List.of(notice("A", null, 1))));

    RecommendedBidResponse res = service.recommend(REPRESENTATIVE, 1, 20);

    assertThat(res.collectedAt()).isNull();
    assertThat(res.items()).hasSize(1);
    assertThat(res.totalCount()).isEqualTo(1);
  }

  @Test
  @DisplayName("4. 조건이 모두 비면 빈 목록을 돌려주고 Reader는 부르지 않는다")
  void 빈_조건이면_빈_목록이고_Reader를_부르지_않는다() {
    given(companyConditionService.getConditions(1L))
        .willReturn(new CompanyConditions(List.of(), List.of(), null, null, List.of(), false));
    LocalDateTime end = LocalDateTime.of(2026, 12, 2, 8, 0);
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.of(end));

    RecommendedBidResponse res = service.recommend(REPRESENTATIVE, 1, 20);

    assertThat(res.items()).isEmpty();
    assertThat(res.totalCount()).isZero();
    assertThat(res.page()).isEqualTo(1);
    assertThat(res.size()).isEqualTo(20);
    assertThat(res.collectedAt()).isEqualTo(end);
    verify(recommendedBidReader, never()).read(any(), anyInt(), anyInt());
  }

  @Test
  @DisplayName("5-1. 협상만 켜져 있으면 빈 조건이 아니라 Reader를 부른다")
  void 협상만_true면_Reader를_부른다() {
    CompanyConditions c = new CompanyConditions(List.of(), List.of(), null, null, List.of(), true);
    given(companyConditionService.getConditions(1L)).willReturn(c);

    service.recommend(REPRESENTATIVE, 1, 20);

    verify(recommendedBidReader).read(c, 1, 20);
  }

  @Test
  @DisplayName("5-2. 분류만 있으면 빈 조건이 아니라 Reader를 부른다")
  void 분류만_있으면_Reader를_부른다() {
    CompanyConditions c =
        new CompanyConditions(List.of(), List.of(), null, null, List.of("물품"), false);
    given(companyConditionService.getConditions(1L)).willReturn(c);

    service.recommend(REPRESENTATIVE, 1, 20);

    verify(recommendedBidReader).read(c, 1, 20);
  }

  @Test
  @DisplayName("5-3. 예산 하한 0만 있어도 빈 조건이 아니라 Reader를 부른다")
  void 예산_하한_0만_있어도_Reader를_부른다() {
    CompanyConditions c = new CompanyConditions(List.of(), List.of(), 0L, null, List.of(), false);
    given(companyConditionService.getConditions(1L)).willReturn(c);

    service.recommend(REPRESENTATIVE, 1, 20);

    verify(recommendedBidReader).read(c, 1, 20);
  }

  @Test
  @DisplayName("6. 조건 서비스의 401이 그대로 나가고 Reader는 부르지 않는다")
  void 조건_서비스의_401이_그대로_나간다() {
    BusinessException unauthorized = new BusinessException(ErrorCode.UNAUTHORIZED);
    given(companyConditionService.getConditions(1L)).willThrow(unauthorized);

    assertThatThrownBy(() -> service.recommend(REPRESENTATIVE, 1, 20)).isSameAs(unauthorized);
    verify(recommendedBidReader, never()).read(any(), anyInt(), anyInt());
  }

  @Test
  @DisplayName("7. 구성원도 자기 id로 조건을 읽고 대표와 같은 조건이면 같은 응답이다")
  void 구성원도_대표와_같은_응답을_받는다() {
    given(recommendedBidReader.read(AI_CONDITIONS, 1, 20))
        .willReturn(new RecommendedBidResult(1, 0, List.of(notice("A", null, 1))));

    RecommendedBidResponse staff = service.recommend(STAFF, 1, 20);
    RecommendedBidResponse representative = service.recommend(REPRESENTATIVE, 1, 20);

    verify(companyConditionService).getConditions(2L);
    assertThat(staff).isEqualTo(representative);
  }

  private List<String> topLevelKeys(RecommendedBidResponse res) {
    JsonNode json = new ObjectMapper().findAndRegisterModules().valueToTree(res);
    List<String> names = new ArrayList<>();
    json.fieldNames().forEachRemaining(names::add);
    return names;
  }

  @Test
  @DisplayName("12. FR-BID-01.23 조건이 모두 빈 회사는 closingThisWeekCount가 0이다")
  void 빈_조건이면_이번_주_마감_수가_0이다() {
    given(companyConditionService.getConditions(1L))
        .willReturn(new CompanyConditions(List.of(), List.of(), null, null, List.of(), false));

    RecommendedBidResponse res = service.recommend(REPRESENTATIVE, 1, 20);

    assertThat(res.closingThisWeekCount()).isZero();
  }

  @Test
  @DisplayName("10. 응답 JSON 최상위 키가 정확히 6개이고 preSpecs는 없다")
  void 응답_JSON_최상위_키에_preSpecs가_없다() {
    RecommendedBidResponse res = recommendTwoCards();

    assertThat(topLevelKeys(res))
        .containsExactlyInAnyOrder(
            "items", "page", "size", "totalCount", "closingThisWeekCount", "collectedAt");
  }

  @Test
  @DisplayName("11. 빈 조건 응답도 같은 6개 키이고 items는 빈 배열, totalCount는 0이다")
  void 빈_조건_응답도_같은_6개_키다() {
    given(companyConditionService.getConditions(1L))
        .willReturn(new CompanyConditions(List.of(), List.of(), null, null, List.of(), false));

    RecommendedBidResponse res = service.recommend(REPRESENTATIVE, 1, 20);

    JsonNode json = new ObjectMapper().findAndRegisterModules().valueToTree(res);
    assertThat(topLevelKeys(res))
        .containsExactlyInAnyOrder(
            "items", "page", "size", "totalCount", "closingThisWeekCount", "collectedAt");
    assertThat(json.get("items").isArray()).isTrue();
    assertThat(json.get("items")).isEmpty();
    assertThat(json.get("totalCount").asLong()).isZero();
  }
}
