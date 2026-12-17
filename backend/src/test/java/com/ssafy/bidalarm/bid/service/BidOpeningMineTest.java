package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidOpeningResult;
import com.ssafy.bidalarm.bid.domain.BidOpeningRow;
import com.ssafy.bidalarm.bid.domain.BidOpeningStatus;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import com.ssafy.bidalarm.bid.dto.BidOpeningResponse;
import com.ssafy.bidalarm.company.mapper.CompanyProfileMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.client.G2bAwardClient;
import com.ssafy.bidalarm.global.client.G2bOpeningRow;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** FR-BID-07.5 「우리 회사」 표시. 시계는 2026-12-14 11:20:00 KST 고정, 저장분 OK 6줄. */
class BidOpeningMineTest {

  private static final String NO = "R26BK01743600";
  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 11, 20, 0);
  private static final long COMPANY_A = 10L;
  private static final long COMPANY_B = 20L;

  private BidNoticeFinder finder;
  private BidOpeningStore store;
  private G2bAwardClient client;
  private CompanyProfileMapper companyMapper;
  private BidOpeningService service;

  @BeforeEach
  void setUp() {
    finder = mock(BidNoticeFinder.class);
    store = mock(BidOpeningStore.class);
    client = mock(G2bAwardClient.class);
    companyMapper = mock(CompanyProfileMapper.class);
    Clock clock = Clock.fixed(Instant.parse("2026-12-14T02:20:00Z"), KST);
    service = new BidOpeningService(finder, store, client, clock, companyMapper);

    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", NO);
    ReflectionTestUtils.setField(n, "bidOrd", "000");
    ReflectionTestUtils.setField(n, "status", BidStatus.ACTIVE);
    ReflectionTestUtils.setField(n, "openAt", NOW.minusHours(1));
    when(finder.find(NO)).thenReturn(n);
    givenSaved(cleaned());
  }

  private void givenSaved(List<BidOpeningRow> rows) {
    when(store.find(NO))
        .thenReturn(Optional.of(new BidOpeningResult(BidOpeningStatus.OK, NOW, rows)));
  }

  private void givenCompanyNo(long companyId, String businessNo) {
    when(companyMapper.findBusinessNo(companyId)).thenReturn(businessNo);
  }

  private static AuthMember member(long companyId) {
    return new AuthMember(1L, companyId, "USER");
  }

  private static G2bOpeningRow g(
      String rank, String name, String bizNo, String amt, String rate, String remark) {
    return new G2bOpeningRow(rank, name, bizNo, amt, rate, remark, "000", "000");
  }

  private static List<BidOpeningRow> cleaned() {
    return new BidOpeningRowCleaner()
        .clean(
            List.of(
                g("1", "동우바이오(주)", "3058157751", "154100", "88.201", "정상"),
                g("2", "(주)그린월드", "1258123131", "154347", "88.342", "정상"),
                g("3", "주식회사 삼미환경", "1268158308", "154500", "88.43", "정상"),
                g("4", "주식회사 케이비아이울트라", "1258147787", "154520", "88.441", "정상"),
                g("5", "주식회사 청림", "3128132137", "156050", "89.317", "정상"),
                g("", "주식회사 그린웨이", "3018129326", "153530", "87.874", "낙찰하한선 미달")));
  }

  private static List<Boolean> mines(BidOpeningResponse res) {
    return res.rows().stream().map(BidOpeningResponse.Row::mine).toList();
  }

  // 케이스 1
  @Test
  void 회사_번호가_3순위와_같으면_3순위_줄만_mine이_true이고_1순위_요약은_false다() {
    givenCompanyNo(COMPANY_A, "1268158308");

    BidOpeningResponse res = service.get(NO, member(COMPANY_A));

    assertThat(mines(res)).containsExactly(false, false, true, false, false, false);
    assertThat(res.firstPlace().mine()).isFalse();
  }

  // 케이스 2
  @Test
  void 회사_번호가_1순위와_같으면_1순위_줄과_firstPlace_모두_mine이_true다() {
    givenCompanyNo(COMPANY_A, "3058157751");

    BidOpeningResponse res = service.get(NO, member(COMPANY_A));

    assertThat(mines(res)).containsExactly(true, false, false, false, false, false);
    assertThat(res.firstPlace().mine()).isTrue();
  }

  // 케이스 3
  @Test
  void 같은_번호의_줄이_둘이면_둘_다_mine이_true다() {
    List<BidOpeningRow> rows = new ArrayList<>(cleaned());
    BidOpeningRow second = rows.get(1);
    rows.set(
        1,
        new BidOpeningRow(
            second.rank(),
            second.companyName(),
            "3058157751",
            second.bidAmount(),
            second.bidRate(),
            second.remark()));
    givenSaved(rows);
    givenCompanyNo(COMPANY_A, "3058157751");

    BidOpeningResponse res = service.get(NO, member(COMPANY_A));

    assertThat(mines(res)).containsExactly(true, true, false, false, false, false);
  }

  // 케이스 4
  @Test
  void 회사_번호에_하이픈이_있어도_지우고_비교해_1순위가_mine이다() {
    givenCompanyNo(COMPANY_A, "305-81-57751");

    BidOpeningResponse res = service.get(NO, member(COMPANY_A));

    assertThat(mines(res)).containsExactly(true, false, false, false, false, false);
    assertThat(res.firstPlace().mine()).isTrue();
  }

  // 케이스 4
  @Test
  void 회사_번호가_10자리_숫자가_아니면_번호_없음과_같아_모두_false다() {
    givenCompanyNo(COMPANY_A, "12345");

    BidOpeningResponse res = service.get(NO, member(COMPANY_A));

    assertThat(mines(res)).containsOnly(false);
    assertThat(res.firstPlace().mine()).isFalse();
  }

  // 케이스 5
  @Test
  void 비로그인이면_모두_false이고_회사_번호를_조회하지_않는다() {
    BidOpeningResponse res = service.get(NO, null);

    assertThat(mines(res)).hasSize(6).containsOnly(false);
    assertThat(res.firstPlace().mine()).isFalse();
    verifyNoInteractions(companyMapper);
  }

  // 케이스 5
  @Test
  void 회사_번호가_없으면_모두_false다() {
    givenCompanyNo(COMPANY_A, null);

    BidOpeningResponse res = service.get(NO, member(COMPANY_A));

    assertThat(mines(res)).hasSize(6).containsOnly(false);
    assertThat(res.firstPlace().mine()).isFalse();
  }

  // 케이스 6
  @Test
  void 줄의_번호가_null이면_회사_번호가_있어도_그_줄은_false다() {
    List<BidOpeningRow> rows = new ArrayList<>(cleaned());
    BidOpeningRow last = rows.get(5);
    rows.set(
        5,
        new BidOpeningRow(
            last.rank(),
            last.companyName(),
            null,
            last.bidAmount(),
            last.bidRate(),
            last.remark()));
    givenSaved(rows);
    givenCompanyNo(COMPANY_A, "3058157751");

    BidOpeningResponse res = service.get(NO, member(COMPANY_A));

    assertThat(mines(res)).containsExactly(true, false, false, false, false, false);
  }

  // 케이스 7
  @Test
  void 같은_저장분을_두_회사가_차례로_부르면_각자_자기_줄만_mine이고_조달청은_부르지_않는다() {
    givenCompanyNo(COMPANY_A, "3058157751");
    givenCompanyNo(COMPANY_B, "1268158308");

    BidOpeningResponse a = service.get(NO, member(COMPANY_A));
    BidOpeningResponse b = service.get(NO, member(COMPANY_B));

    assertThat(mines(a)).containsExactly(true, false, false, false, false, false);
    assertThat(mines(b)).containsExactly(false, false, true, false, false, false);
    verifyNoInteractions(client);
  }
}
