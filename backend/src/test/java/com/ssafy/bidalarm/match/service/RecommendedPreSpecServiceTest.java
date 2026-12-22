package com.ssafy.bidalarm.match.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.match.domain.ScoredPreSpec;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResponse;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResult;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecSummary;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

/** FR-MATCH-01.7 맞춤 사전규격 응답 조립 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecommendedPreSpecServiceTest {

  private static final AuthMember REPRESENTATIVE = new AuthMember(1L, 10L, "REPRESENTATIVE");
  private static final AuthMember STAFF = new AuthMember(2L, 10L, "STAFF");
  private static final CompanyConditions AI_CONDITIONS =
      new CompanyConditions(List.of("AI"), List.of(), null, null, List.of(), false);
  private static final CompanyConditions EMPTY_CONDITIONS =
      new CompanyConditions(List.of(), List.of(), null, null, List.of(), false);
  private static final LocalDateTime PRE_SPEC_END = LocalDateTime.of(2026, 12, 3, 9, 0);
  private static final LocalDateTime BID_END = LocalDateTime.of(2026, 12, 3, 8, 0);

  @Mock CompanyConditionService companyConditionService;
  @Mock RecommendedPreSpecReader recommendedPreSpecReader;
  @Mock CollectLogMapper collectLogMapper;
  @Mock WatchMapper watchMapper;

  @InjectMocks RecommendedPreSpecService service;

  @BeforeEach
  void 기본값_AI조건과_빈_결과_수집기록_있음() {
    given(companyConditionService.getConditions(1L)).willReturn(AI_CONDITIONS);
    given(companyConditionService.getConditions(2L)).willReturn(AI_CONDITIONS);
    given(recommendedPreSpecReader.read(any(), any(), anyInt(), anyInt()))
        .willReturn(new RecommendedPreSpecResult(0, List.of()));
    given(collectLogMapper.findLastPreSpecSuccessEnd()).willReturn(Optional.of(PRE_SPEC_END));
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.of(BID_END));
    given(watchMapper.findWatchedPreSpecNos(anyLong(), anyCollection())).willReturn(List.of());
  }

  private ScoredPreSpec preSpec(String no, Long budget, String attachmentUrl) {
    ScoredPreSpec p = new ScoredPreSpec();
    ReflectionTestUtils.setField(p, "preSpecNo", no);
    ReflectionTestUtils.setField(p, "title", "사업-" + no);
    ReflectionTestUtils.setField(p, "demandAgencyName", "기관-" + no);
    ReflectionTestUtils.setField(p, "budgetAmount", budget);
    ReflectionTestUtils.setField(p, "opinionCloseAt", LocalDateTime.of(2026, 12, 10, 18, 0));
    ReflectionTestUtils.setField(p, "registeredAt", LocalDateTime.of(2026, 12, 1, 9, 0));
    ReflectionTestUtils.setField(p, "specDocUrl", attachmentUrl);
    return p;
  }

  private ScoredPreSpec preSpecA() {
    return preSpec("A", 0L, null);
  }

  private ScoredPreSpec preSpecB() {
    return preSpec("B", 5000L, "http://doc/B");
  }

  private RecommendedPreSpecResponse recommendTwoCards() {
    given(recommendedPreSpecReader.read(AI_CONDITIONS, RecommendedPreSpecSort.SCORE, 2, 10))
        .willReturn(new RecommendedPreSpecResult(25, List.of(preSpecA(), preSpecB())));
    return service.recommend(REPRESENTATIVE, RecommendedPreSpecSort.SCORE, 2, 10);
  }

  private List<String> keys(JsonNode json) {
    List<String> names = new ArrayList<>();
    json.fieldNames().forEachRemaining(names::add);
    return names;
  }

  @Test
  @DisplayName("1. 조회 결과가 값 그대로 카드와 page·size·totalCount로 조립된다")
  void 조회_결과가_응답으로_조립된다() {
    RecommendedPreSpecResponse res = recommendTwoCards();

    assertThat(res.items())
        .containsExactly(
            new RecommendedPreSpecSummary(
                "A",
                "사업-A",
                "기관-A",
                0L,
                LocalDateTime.of(2026, 12, 10, 18, 0),
                LocalDateTime.of(2026, 12, 1, 9, 0),
                null,
                false,
                List.of()),
            new RecommendedPreSpecSummary(
                "B",
                "사업-B",
                "기관-B",
                5000L,
                LocalDateTime.of(2026, 12, 10, 18, 0),
                LocalDateTime.of(2026, 12, 1, 9, 0),
                "http://doc/B",
                false,
                List.of()));
    assertThat(res.page()).isEqualTo(2);
    assertThat(res.size()).isEqualTo(10);
    assertThat(res.totalCount()).isEqualTo(25);
  }

  @Test
  @DisplayName("2. 응답 JSON 최상위 5개 키, 카드 9개 키이고 score는 없다")
  void 응답_JSON_키가_정해진_이름이다() {
    RecommendedPreSpecResponse res = recommendTwoCards();

    JsonNode json = new ObjectMapper().findAndRegisterModules().valueToTree(res);

    assertThat(keys(json))
        .containsExactlyInAnyOrder("items", "page", "size", "totalCount", "collectedAt");
    assertThat(keys(json.get("items").get(0)))
        .containsExactlyInAnyOrder(
            "preSpecNo",
            "title",
            "demandAgencyName",
            "budgetAmount",
            "opinionCloseAt",
            "registeredAt",
            "attachmentUrl",
            "watched",
            "matchedKeywords");
  }

  @Test
  @DisplayName("3-1. 사전규격 수집 기록 시각이 collectedAt이 된다 (공고 시각이 아니다)")
  void 사전규격_수집_기록이_collectedAt이다() {
    RecommendedPreSpecResponse res =
        service.recommend(REPRESENTATIVE, RecommendedPreSpecSort.SCORE, 1, 20);

    assertThat(res.collectedAt()).isEqualTo(PRE_SPEC_END);
  }

  @Test
  @DisplayName("3-2. 사전규격 수집 기록이 없으면 collectedAt이 null이고 목록은 정상이다")
  void 수집_기록이_없으면_collectedAt이_null이다() {
    given(collectLogMapper.findLastPreSpecSuccessEnd()).willReturn(Optional.empty());
    given(recommendedPreSpecReader.read(AI_CONDITIONS, RecommendedPreSpecSort.SCORE, 1, 20))
        .willReturn(new RecommendedPreSpecResult(1, List.of(preSpecA())));

    RecommendedPreSpecResponse res =
        service.recommend(REPRESENTATIVE, RecommendedPreSpecSort.SCORE, 1, 20);

    assertThat(res.collectedAt()).isNull();
    assertThat(res.items()).hasSize(1);
    assertThat(res.totalCount()).isEqualTo(1);
  }

  @Test
  @DisplayName("4. 조건이 모두 비면 빈 목록이고 Reader·찜 조회는 부르지 않는다")
  void 빈_조건이면_빈_목록이고_Reader와_찜_조회를_부르지_않는다() {
    given(companyConditionService.getConditions(1L)).willReturn(EMPTY_CONDITIONS);

    RecommendedPreSpecResponse res =
        service.recommend(REPRESENTATIVE, RecommendedPreSpecSort.SCORE, 1, 20);

    assertThat(res).isNotNull();
    assertThat(res.items()).isEmpty();
    assertThat(res.totalCount()).isZero();
    assertThat(res.page()).isEqualTo(1);
    assertThat(res.size()).isEqualTo(20);
    assertThat(res.collectedAt()).isEqualTo(PRE_SPEC_END);
    verify(recommendedPreSpecReader, never()).read(any(), any(), anyInt(), anyInt());
    verify(watchMapper, never()).findWatchedPreSpecNos(anyLong(), anyCollection());
  }

  static List<CompanyConditions> 빈_조건이_아닌_조건들() {
    return List.of(
        new CompanyConditions(List.of(), List.of(), null, null, List.of("물품"), false),
        new CompanyConditions(List.of(), List.of(), null, null, List.of(), true),
        new CompanyConditions(List.of(), List.of(), 0L, null, List.of(), false));
  }

  @ParameterizedTest(name = "5. 빈 조건이 아니라 Reader를 부른다 ({0})")
  @MethodSource("빈_조건이_아닌_조건들")
  void 분류_협상_예산하한0_조건이면_Reader를_부른다(CompanyConditions conditions) {
    given(companyConditionService.getConditions(1L)).willReturn(conditions);

    service.recommend(REPRESENTATIVE, RecommendedPreSpecSort.SCORE, 1, 20);

    verify(recommendedPreSpecReader).read(conditions, RecommendedPreSpecSort.SCORE, 1, 20);
  }

  @Test
  @DisplayName("6. 회사가 찜한 사전규격만 watched true이고 찜 조회는 회사 10과 [A, B]로 한 번이다")
  void 찜한_사전규격만_watched가_true다() {
    given(recommendedPreSpecReader.read(AI_CONDITIONS, RecommendedPreSpecSort.SCORE, 1, 20))
        .willReturn(new RecommendedPreSpecResult(2, List.of(preSpecA(), preSpecB())));
    given(watchMapper.findWatchedPreSpecNos(10L, List.of("A", "B"))).willReturn(List.of("A"));

    RecommendedPreSpecResponse res =
        service.recommend(REPRESENTATIVE, RecommendedPreSpecSort.SCORE, 1, 20);

    assertThat(res.items())
        .extracting(RecommendedPreSpecSummary::watched)
        .containsExactly(true, false);
    verify(watchMapper, times(1)).findWatchedPreSpecNos(10L, List.of("A", "B"));
  }

  @Test
  @DisplayName("7. 조건은 있는데 0건이면 빈 목록이고 찜 조회는 하지 않는다")
  void 결과가_0건이면_찜_조회를_하지_않는다() {
    RecommendedPreSpecResponse res =
        service.recommend(REPRESENTATIVE, RecommendedPreSpecSort.SCORE, 1, 20);

    assertThat(res).isNotNull();
    assertThat(res.items()).isEmpty();
    assertThat(res.totalCount()).isZero();
    verify(recommendedPreSpecReader).read(AI_CONDITIONS, RecommendedPreSpecSort.SCORE, 1, 20);
    verify(watchMapper, never()).findWatchedPreSpecNos(anyLong(), anyCollection());
  }

  @Test
  @DisplayName("8. 조건 서비스의 401이 그대로 나가고 Reader는 부르지 않는다")
  void 조건_서비스의_401이_그대로_나간다() {
    BusinessException unauthorized = new BusinessException(ErrorCode.UNAUTHORIZED);
    given(companyConditionService.getConditions(1L)).willThrow(unauthorized);

    assertThatThrownBy(() -> service.recommend(REPRESENTATIVE, RecommendedPreSpecSort.SCORE, 1, 20))
        .isSameAs(unauthorized);
    verify(companyConditionService).getConditions(1L);
    verify(recommendedPreSpecReader, never()).read(any(), any(), anyInt(), anyInt());
  }

  @Test
  @DisplayName("9. 같은 회사의 대표와 구성원은 같은 응답을 받는다")
  void 구성원도_대표와_같은_응답을_받는다() {
    given(recommendedPreSpecReader.read(AI_CONDITIONS, RecommendedPreSpecSort.SCORE, 1, 20))
        .willReturn(new RecommendedPreSpecResult(1, List.of(preSpecA())));

    RecommendedPreSpecResponse staff =
        service.recommend(STAFF, RecommendedPreSpecSort.SCORE, 1, 20);
    RecommendedPreSpecResponse representative =
        service.recommend(REPRESENTATIVE, RecommendedPreSpecSort.SCORE, 1, 20);

    verify(companyConditionService).getConditions(2L);
    assertThat(staff).isNotNull();
    assertThat(staff).isEqualTo(representative);
  }
}
