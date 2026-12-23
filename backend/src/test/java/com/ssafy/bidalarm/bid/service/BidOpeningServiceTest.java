package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidOpeningResult;
import com.ssafy.bidalarm.bid.domain.BidOpeningRow;
import com.ssafy.bidalarm.bid.domain.BidOpeningStatus;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import com.ssafy.bidalarm.bid.dto.BidOpeningResponse;
import com.ssafy.bidalarm.global.client.G2bApiException;
import com.ssafy.bidalarm.global.client.G2bAwardClient;
import com.ssafy.bidalarm.global.client.G2bCallException;
import com.ssafy.bidalarm.global.client.G2bConfigException;
import com.ssafy.bidalarm.global.client.G2bOpeningRow;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

/** FR-BID-07.4 개찰 결과 서비스. 시계는 2026-12-14 11:20:00 KST 고정, 정리는 실물. */
@ExtendWith(OutputCaptureExtension.class)
class BidOpeningServiceTest {

  private static final String NO = "R26BK01743600";
  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 11, 20, 0);

  private BidNoticeFinder finder;
  private BidOpeningStore store;
  private G2bAwardClient client;
  private BidOpeningService service;

  @BeforeEach
  void setUp() {
    finder = mock(BidNoticeFinder.class);
    store = mock(BidOpeningStore.class);
    client = mock(G2bAwardClient.class);
    Clock clock = Clock.fixed(Instant.parse("2026-12-14T02:20:00Z"), KST);
    service = new BidOpeningService(finder, store, client, clock);
    when(store.find(NO)).thenReturn(Optional.empty());
  }

  private void givenNotice(BidStatus status, LocalDateTime openAt) {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", NO);
    ReflectionTestUtils.setField(n, "bidOrd", "000");
    ReflectionTestUtils.setField(n, "status", status);
    ReflectionTestUtils.setField(n, "openAt", openAt);
    when(finder.find(NO)).thenReturn(n);
  }

  private static G2bOpeningRow g(
      String rank, String name, String bizNo, String amt, String rate, String remark) {
    return new G2bOpeningRow(rank, name, bizNo, amt, rate, remark, "000", "000");
  }

  private static List<G2bOpeningRow> sample() {
    return List.of(
        g("1", "동우바이오(주)", "3058157751", "154100", "88.201", "정상"),
        g("2", "(주)그린월드", "1258123131", "154347", "88.342", "정상"),
        g("3", "주식회사 삼미환경", "1268158308", "154500", "88.43", "정상"),
        g("4", "주식회사 케이비아이울트라", "1258147787", "154520", "88.441", "정상"),
        g("5", "주식회사 청림", "3128132137", "156050", "89.317", "정상"),
        g("", "주식회사 그린웨이", "3018129326", "153530", "87.874", "낙찰하한선 미달"));
  }

  private static List<BidOpeningRow> cleaned() {
    return new BidOpeningRowCleaner().clean(sample());
  }

  // 케이스 1
  @Test
  void 개찰이_끝났고_저장분이_없으면_조달청_6줄을_정리해_OK로_저장하고_응답한다() {
    givenNotice(BidStatus.ACTIVE, NOW.minusHours(1));
    when(client.fetchOpeningRows(NO)).thenReturn(sample());

    BidOpeningResponse res = service.get(NO);

    assertThat(res.status()).isEqualTo("OK");
    assertThat(res.fetchedAt()).isEqualTo("2026-12-14T11:20:00+09:00");
    assertThat(res.totalCount()).isEqualTo(6);
    assertThat(res.rows()).hasSize(6);
    assertThat(res.rows()).allMatch(r -> !r.mine());
    assertThat(res.rows().get(0).companyName()).isEqualTo("동우바이오(주)");
    assertThat(res.rows().get(5).rank()).isNull();
    assertThat(res.firstPlace().companyName()).isEqualTo("동우바이오(주)");
    assertThat(res.firstPlace().bidAmount()).isEqualTo(154100L);
    assertThat(res.firstPlace().bidRate()).isEqualByComparingTo(new BigDecimal("88.201"));
    assertThat(res.firstPlace().mine()).isFalse();
    verify(client, times(1)).fetchOpeningRows(NO);
    verify(store, times(1)).replace(NO, BidOpeningStatus.OK, NOW, cleaned());
  }

  // 케이스 2
  @Test
  void open_at이_지금과_같으면_개찰이_끝난_것으로_보고_조달청을_부른다() {
    givenNotice(BidStatus.ACTIVE, NOW);
    when(client.fetchOpeningRows(NO)).thenReturn(sample());

    BidOpeningResponse res = service.get(NO);

    assertThat(res.status()).isEqualTo("OK");
    verify(client, times(1)).fetchOpeningRows(NO);
  }

  // 케이스 3
  @Test
  void open_at이_지금보다_1초_뒤면_NOT_OPENED이고_조달청과_저장을_부르지_않는다() {
    givenNotice(BidStatus.ACTIVE, NOW.plusSeconds(1));

    BidOpeningResponse res = service.get(NO);

    assertNotOpenedShape(res, "NOT_OPENED");
    verifyNoInteractions(client);
    verify(store, never()).replace(any(), any(), any(), any());
  }

  // 케이스 3
  @Test
  void open_at이_없으면_NOT_OPENED이고_조달청과_저장을_부르지_않는다() {
    givenNotice(BidStatus.ACTIVE, null);

    BidOpeningResponse res = service.get(NO);

    assertNotOpenedShape(res, "NOT_OPENED");
    verifyNoInteractions(client);
    verify(store, never()).replace(any(), any(), any(), any());
  }

  private static void assertNotOpenedShape(BidOpeningResponse res, String status) {
    assertThat(res.status()).isEqualTo(status);
    assertThat(res.fetchedAt()).isNull();
    assertThat(res.totalCount()).isZero();
    assertThat(res.firstPlace()).isNull();
    assertThat(res.rows()).isEmpty();
  }

  // 케이스 4
  @Test
  void 최신_차수가_취소면_open_at이_지났어도_CANCELED이고_조달청과_저장을_부르지_않는다() {
    givenNotice(BidStatus.CANCELED, NOW.minusHours(1));

    BidOpeningResponse res = service.get(NO);

    assertNotOpenedShape(res, "CANCELED");
    verifyNoInteractions(client);
    verify(store, never()).replace(any(), any(), any(), any());
  }

  // 케이스 5
  @Test
  void 저장분_OK가_있어도_최신_차수가_취소면_CANCELED이고_저장분을_건드리지_않는다() {
    givenNotice(BidStatus.CANCELED, NOW.minusHours(1));
    when(store.find(NO))
        .thenReturn(
            Optional.of(new BidOpeningResult(BidOpeningStatus.OK, NOW.minusHours(1), cleaned())));

    BidOpeningResponse res = service.get(NO);

    assertNotOpenedShape(res, "CANCELED");
    verifyNoInteractions(client);
    verify(store, never()).replace(any(), any(), any(), any());
  }

  // 케이스 5
  @Test
  void 저장분_OK가_있어도_open_at이_미래로_미뤄졌으면_NOT_OPENED이고_저장분을_건드리지_않는다() {
    givenNotice(BidStatus.ACTIVE, NOW.plusDays(1));
    when(store.find(NO))
        .thenReturn(
            Optional.of(new BidOpeningResult(BidOpeningStatus.OK, NOW.minusHours(1), cleaned())));

    BidOpeningResponse res = service.get(NO);

    assertNotOpenedShape(res, "NOT_OPENED");
    verifyNoInteractions(client);
    verify(store, never()).replace(any(), any(), any(), any());
  }

  // 케이스 6
  @Test
  void 저장분_OK가_있으면_조달청을_부르지_않고_저장분_줄과_저장_시각으로_응답한다() {
    givenNotice(BidStatus.ACTIVE, NOW.minusDays(1));
    LocalDateTime savedAt = LocalDateTime.of(2026, 12, 14, 10, 0, 0);
    when(store.find(NO))
        .thenReturn(Optional.of(new BidOpeningResult(BidOpeningStatus.OK, savedAt, cleaned())));

    BidOpeningResponse res = service.get(NO);

    assertThat(res.status()).isEqualTo("OK");
    assertThat(res.fetchedAt()).isEqualTo("2026-12-14T10:00:00+09:00");
    assertThat(res.totalCount()).isEqualTo(6);
    assertThat(res.rows().get(2).companyName()).isEqualTo("주식회사 삼미환경");
    assertThat(res.rows().get(2).bidRate()).isEqualByComparingTo(new BigDecimal("88.43"));
    verifyNoInteractions(client);
    verify(store, never()).replace(any(), any(), any(), any());
  }

  // 케이스 7
  @Test
  void 첫_호출이_0건이면_EMPTY로_저장하고_EMPTY로_응답한다() {
    givenNotice(BidStatus.ACTIVE, NOW.minusHours(1));
    when(client.fetchOpeningRows(NO)).thenReturn(List.of());

    BidOpeningResponse res = service.get(NO);

    assertThat(res.status()).isEqualTo("EMPTY");
    assertThat(res.fetchedAt()).isEqualTo("2026-12-14T11:20:00+09:00");
    assertThat(res.totalCount()).isZero();
    assertThat(res.firstPlace()).isNull();
    assertThat(res.rows()).isEmpty();
    verify(store, times(1)).replace(NO, BidOpeningStatus.EMPTY, NOW, List.of());
  }

  // 케이스 8
  @Test
  void 저장분_EMPTY가_59분_59초_전이면_다시_부르지_않고_EMPTY로_응답한다() {
    givenNotice(BidStatus.ACTIVE, NOW.minusDays(1));
    LocalDateTime savedAt = NOW.minus(Duration.ofMinutes(59).plusSeconds(59));
    when(store.find(NO))
        .thenReturn(Optional.of(new BidOpeningResult(BidOpeningStatus.EMPTY, savedAt, List.of())));

    BidOpeningResponse res = service.get(NO);

    assertThat(res.status()).isEqualTo("EMPTY");
    assertThat(res.fetchedAt()).isEqualTo("2026-12-14T10:20:01+09:00");
    verifyNoInteractions(client);
    verify(store, never()).replace(any(), any(), any(), any());
  }

  // 케이스 9
  @Test
  void 저장분_EMPTY가_정확히_1시간_전이면_다시_불러_6줄이면_OK로_바꿔_저장한다() {
    givenNotice(BidStatus.ACTIVE, NOW.minusDays(1));
    when(store.find(NO))
        .thenReturn(
            Optional.of(
                new BidOpeningResult(BidOpeningStatus.EMPTY, NOW.minusHours(1), List.of())));
    when(client.fetchOpeningRows(NO)).thenReturn(sample());

    BidOpeningResponse res = service.get(NO);

    assertThat(res.status()).isEqualTo("OK");
    assertThat(res.totalCount()).isEqualTo(6);
    verify(store, times(1)).replace(NO, BidOpeningStatus.OK, NOW, cleaned());
  }

  // 케이스 10
  @Test
  void 저장분_EMPTY가_1시간_지나_다시_불렀는데_또_0건이면_시각만_지금으로_바꿔_저장한다() {
    givenNotice(BidStatus.ACTIVE, NOW.minusDays(1));
    when(store.find(NO))
        .thenReturn(
            Optional.of(
                new BidOpeningResult(BidOpeningStatus.EMPTY, NOW.minusHours(1), List.of())));
    when(client.fetchOpeningRows(NO)).thenReturn(List.of());

    BidOpeningResponse res = service.get(NO);

    assertThat(res.status()).isEqualTo("EMPTY");
    assertThat(res.fetchedAt()).isEqualTo("2026-12-14T11:20:00+09:00");
    verify(store, times(1)).replace(NO, BidOpeningStatus.EMPTY, NOW, List.of());
  }

  // 케이스 11
  @Test
  void 조달청_호출이_실패하면_G2B_UNAVAILABLE이고_저장하지_않는다() {
    assertG2bFailure(new G2bCallException("호출 실패", null));
  }

  // 케이스 11
  @Test
  void 조달청이_오류_코드를_주면_G2B_UNAVAILABLE이고_저장하지_않는다() {
    assertG2bFailure(new G2bApiException("99", "오류"));
  }

  // 케이스 11
  @Test
  void 조달청_키가_없으면_G2B_UNAVAILABLE이고_저장하지_않는다() {
    assertG2bFailure(new G2bConfigException("키 없음"));
  }

  private void assertG2bFailure(RuntimeException cause) {
    givenNotice(BidStatus.ACTIVE, NOW.minusHours(1));
    when(client.fetchOpeningRows(NO)).thenThrow(cause);

    assertThatThrownBy(() -> service.get(NO))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.G2B_UNAVAILABLE);
    verify(store, never()).replace(any(), any(), any(), any());
  }

  // BUG-1820
  @Test
  void 개찰_결과_조회가_호출_실패하면_로그에_공고번호와_예외_이름이_남는다(CapturedOutput output) {
    assertG2bFailure(new G2bCallException("호출 실패", null));

    assertThat(output.getAll().lines().filter(l -> l.contains("WARN")))
        .anySatisfy(l -> assertThat(l).contains(NO).contains("G2bCallException"));
  }

  // BUG-1820
  @Test
  void 개찰_결과_조회가_설정_오류면_로그에_예외_이름이_남는다(CapturedOutput output) {
    assertG2bFailure(new G2bConfigException("키 없음"));

    assertThat(output.getAll().lines().filter(l -> l.contains("WARN")))
        .anySatisfy(l -> assertThat(l).contains("G2bConfigException"));
  }

  // 케이스 12
  @Test
  void 동시_첫_저장으로_중복_키_예외가_나면_다시_읽은_저장분으로_OK_응답한다() {
    givenNotice(BidStatus.ACTIVE, NOW.minusHours(1));
    when(client.fetchOpeningRows(NO)).thenReturn(sample());
    LocalDateTime savedAt = LocalDateTime.of(2026, 12, 14, 11, 19, 59);
    when(store.find(NO))
        .thenReturn(
            Optional.empty(),
            Optional.of(new BidOpeningResult(BidOpeningStatus.OK, savedAt, cleaned())));
    doThrow(new DuplicateKeyException("dup")).when(store).replace(any(), any(), any(), any());

    BidOpeningResponse res = service.get(NO);

    assertThat(res.status()).isEqualTo("OK");
    assertThat(res.fetchedAt()).isEqualTo("2026-12-14T11:19:59+09:00");
    assertThat(res.totalCount()).isEqualTo(6);
  }

  // 케이스 12a (#1526 리뷰): MySQL에서 동시 첫 저장은 중복 키가 아니라 교착으로 끝날 수 있다
  @Test
  void 동시_첫_저장이_교착으로_실패하면_다시_읽지_않고_가져온_줄로_OK_응답한다() {
    givenNotice(BidStatus.ACTIVE, NOW.minusHours(1));
    when(client.fetchOpeningRows(NO)).thenReturn(sample());
    when(store.find(NO)).thenReturn(Optional.empty());
    doThrow(new CannotAcquireLockException("deadlock"))
        .when(store)
        .replace(any(), any(), any(), any());

    BidOpeningResponse res = service.get(NO);

    assertThat(res.status()).isEqualTo("OK");
    assertThat(res.fetchedAt()).isEqualTo("2026-12-14T11:20:00+09:00");
    assertThat(res.totalCount()).isEqualTo(6);
    assertThat(res.firstPlace().companyName()).isEqualTo("동우바이오(주)");
    verify(store, times(1)).find(NO);
  }
}
