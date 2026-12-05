package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.service.BidSearchCondition;
import com.ssafy.bidalarm.bid.service.BidSearchReader;
import com.ssafy.bidalarm.bid.service.BidSearchResult;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-02.3 텍스트 조건(키워드·수요기관). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidSearchReaderTextTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneOffset.UTC);

  private static final String A = "R26BK00000001";
  private static final String B = "R26BK00000002";
  private static final String C = "R26BK00000003";
  private static final String D = "R26BK00000004";
  private static final String E = "R26BK00000005";
  private static final String F = "R26BK00000006";

  @Autowired BidSearchMapper mapper;
  @Autowired DataSource dataSource;

  BidNoticeFixture fixture;

  @BeforeEach
  void setUp() {
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    fixture = new BidNoticeFixture(dataSource);
  }

  private BidSearchResult read(String keyword, String agency) {
    BidSearchCondition c = new BidSearchCondition();
    c.setKeyword(keyword);
    c.setAgency(agency);
    return new BidSearchReader(CLOCK, mapper).read(c);
  }

  private void assertFound(String keyword, String agency, String... expected) {
    BidSearchResult result = read(keyword, agency);
    List<String> nos = bidNos(result.items());
    assertThat(nos).containsExactlyInAnyOrder(expected);
    assertThat(result.totalCount()).isEqualTo(nos.size());
  }

  private List<String> bidNos(List<BidNotice> list) {
    return list.stream().map(BidNotice::getBidNo).toList();
  }

  @Test
  @DisplayName("1. 키워드는 공고명에서만 찾고 기관명에만 있는 단어는 안 걸린다")
  void 키워드는_공고명에서만_찾는다() {
    fixture.insertText(A, "000", "스마트 시스템 구축", null, null);
    fixture.insertText(B, "000", "청소 용역", "시스템관리원", "시스템관리원");

    assertFound("시스템", null, A);
  }

  @Test
  @DisplayName("2. 키워드는 대소문자를 무시한다")
  void 키워드_대소문자를_무시한다() {
    fixture.insertText(A, "000", "ICT 서비스", null, null);
    fixture.insertText(B, "000", "청소 용역", null, null);

    assertFound("ict", null, A);
  }

  @ParameterizedTest(name = "3. 키워드 [{0}] 은 AND로 찾는다")
  @ValueSource(strings = {"구축  시스템", "시스템　구축", "시스템\t구축"})
  void 키워드_여러_단어는_공백_종류와_순서와_상관없이_AND이다(String keyword) {
    fixture.insertText(A, "000", "시스템 통합 구축", null, null);
    fixture.insertText(B, "000", "시스템 개발", null, null);

    assertFound(keyword, null, A);
  }

  private void insertWildcardNotices() {
    fixture.insertText(A, "000", "100% 국산", null, null);
    fixture.insertText(B, "000", "1000 대 납품", null, null);
    fixture.insertText(C, "000", "a_b 구축", null, null);
    fixture.insertText(D, "000", "axb 구축", null, null);
    fixture.insertText(E, "000", "a\\b 구축", null, null);
    fixture.insertText(F, "000", "ab 구축", null, null);
  }

  @Test
  @DisplayName("4. 키워드 퍼센트 기호는 글자 그대로 찾는다")
  void 키워드의_퍼센트는_글자_그대로_찾는다() {
    insertWildcardNotices();

    assertFound("100%", null, A);
  }

  @Test
  @DisplayName("4. 키워드 밑줄은 글자 그대로 찾는다")
  void 키워드의_밑줄은_글자_그대로_찾는다() {
    insertWildcardNotices();

    assertFound("a_b", null, C);
  }

  @Test
  @DisplayName("4. 키워드 역슬래시는 글자 그대로 찾는다")
  void 키워드의_역슬래시는_글자_그대로_찾는다() {
    insertWildcardNotices();

    assertFound("a\\b", null, E);
  }

  @Test
  @DisplayName("4. 키워드 퍼센트와 밑줄을 같이 주면 AND로 글자 그대로 찾아 0건이다")
  void 키워드의_퍼센트와_밑줄_AND는_0건이다() {
    insertWildcardNotices();

    assertFound("100% a_b", null);
  }

  @ParameterizedTest(name = "5. 키워드·수요기관 [{0}] 은 조건 없음이다")
  @ValueSource(strings = {"", "   ", "　\t\n"})
  void 비어_있거나_공백뿐인_조건은_조건_없음이다(String blank) {
    fixture.insertText(A, "000", "스마트 시스템 구축", "서울특별시", null);
    fixture.insertText(B, "000", "청소 용역", "부산시", null);
    fixture.insertText(C, "000", "ICT 서비스", null, null);

    assertFound(blank, blank, A, B, C);
  }

  @Test
  @DisplayName("5. 키워드·수요기관이 null이면 조건 없음이다")
  void null_조건은_조건_없음이다() {
    fixture.insertText(A, "000", "스마트 시스템 구축", "서울특별시", null);
    fixture.insertText(B, "000", "청소 용역", "부산시", null);
    fixture.insertText(C, "000", "ICT 서비스", null, null);

    assertFound(null, null, A, B, C);
  }

  private void insertAgencies() {
    fixture.insertText(A, "000", "공고 1", "서울특별시", null);
    fixture.insertText(B, "000", "공고 2", "SEOUL Agency", null);
    fixture.insertText(C, "000", "공고 3", "a_b청", null);
    fixture.insertText(D, "000", "공고 4", "axb청", null);
    fixture.insertText(E, "000", "공고 5", null, null);
    fixture.insertText(F, "000", "공고 6", "부산시", "서울특별시");
  }

  @Test
  @DisplayName("6. 수요기관은 부분 일치로 찾고 NULL·공고기관에만 있는 건 안 나온다")
  void 수요기관은_부분_일치이다() {
    insertAgencies();

    assertFound(null, "서울", A);
  }

  @Test
  @DisplayName("6. 수요기관은 대소문자를 무시한다")
  void 수요기관_대소문자를_무시한다() {
    insertAgencies();

    assertFound(null, "seoul", B);
  }

  @Test
  @DisplayName("6. 수요기관의 밑줄은 글자 그대로 찾는다")
  void 수요기관의_밑줄은_글자_그대로_찾는다() {
    insertAgencies();

    assertFound(null, "a_b", C);
  }

  @Test
  @DisplayName("7. 수요기관 앞뒤 공백은 지우고 찾는다")
  void 수요기관_앞뒤_공백은_지우고_찾는다() {
    fixture.insertText(A, "000", "공고 1", "서울특별시", null);
    fixture.insertText(B, "000", "공고 2", "서울 특별시", null);

    assertFound(null, "\t서울특별시 ", A);
  }

  @Test
  @DisplayName("7. 수요기관 가운데 공백은 그대로 찾아 0건이다")
  void 수요기관_가운데_공백은_그대로_찾는다() {
    fixture.insertText(A, "000", "공고 1", "서울특별시", null);
    fixture.insertText(B, "000", "공고 2", "서울 특별시", null);

    assertFound(null, "서울  특별시");
  }

  @Test
  @DisplayName("8. 키워드와 수요기관을 같이 주면 AND이다")
  void 키워드와_수요기관은_AND이다() {
    fixture.insertText(A, "000", "시스템 구축", "서울특별시", null);
    fixture.insertText(B, "000", "시스템 구축", "부산시", null);
    fixture.insertText(C, "000", "청소 용역", "서울특별시", null);

    assertFound("시스템", "서울", A);
  }

  private void insertTwoOrds() {
    fixture.insertText(A, "000", "시스템 구축", "서울청", null);
    fixture.insertText(A, "001", "청소 용역", "부산청", null);
  }

  private void insertUnrelated() {
    fixture.insertText(B, "000", "도로 포장 공사", "대전시", null);
  }

  private void assertOnlyLatest(String keyword, String agency) {
    BidSearchResult result = read(keyword, agency);
    assertThat(result.items().stream().map(n -> n.getBidNo() + "-" + n.getBidOrd()).toList())
        .containsExactly(A + "-001");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  @Test
  @DisplayName("9. 이전 차수에만 있는 키워드는 안 걸린다")
  void 이전_차수에만_있는_키워드는_안_걸린다() {
    insertTwoOrds();

    assertFound("시스템", null);
  }

  @Test
  @DisplayName("9. 최신 차수의 키워드로 찾는다")
  void 최신_차수의_키워드로_찾는다() {
    insertTwoOrds();
    insertUnrelated();

    assertOnlyLatest("용역", null);
  }

  @Test
  @DisplayName("9. 이전 차수에만 있는 수요기관은 안 걸린다")
  void 이전_차수에만_있는_수요기관은_안_걸린다() {
    insertTwoOrds();

    assertFound(null, "서울");
  }

  @Test
  @DisplayName("9. 최신 차수의 수요기관으로 찾는다")
  void 최신_차수의_수요기관으로_찾는다() {
    insertTwoOrds();
    insertUnrelated();

    assertOnlyLatest(null, "부산");
  }
}
