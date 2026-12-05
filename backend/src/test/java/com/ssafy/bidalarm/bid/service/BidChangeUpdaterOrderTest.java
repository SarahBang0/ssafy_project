package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.domain.BidChangeNotice;
import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

/** FR-DATA-06.3 호출 순서와 트랜잭션 경계 (가짜 mapper·saver, DB 없음). */
class BidChangeUpdaterOrderTest {

  private static final String BID_NO = "R26BK01774687";

  private final List<String> events = new ArrayList<>();
  private boolean inTransaction;

  private BidChangeMapper mapper;
  private BidChangeAttachmentNames attachmentNames;
  private BidChangeSaver saver;
  private BidChangeUpdater updater;

  /** 시작·커밋 시점을 events에 남기는 트랜잭션 관리자. */
  private class RecordingTransactionManager implements PlatformTransactionManager {
    @Override
    public TransactionStatus getTransaction(TransactionDefinition definition) {
      events.add("시작");
      inTransaction = true;
      return new SimpleTransactionStatus();
    }

    @Override
    public void commit(TransactionStatus status) {
      events.add("커밋");
      inTransaction = false;
    }

    @Override
    public void rollback(TransactionStatus status) {
      events.add("롤백");
      inTransaction = false;
    }
  }

  @BeforeEach
  void setUp() {
    mapper = mock(BidChangeMapper.class);
    attachmentNames = mock(BidChangeAttachmentNames.class);
    saver = mock(BidChangeSaver.class);
    updater =
        new BidChangeUpdater(
            mapper,
            attachmentNames,
            new BidChangeCalculator(),
            saver,
            new TransactionTemplate(new RecordingTransactionManager()));
  }

  private static BidChangeNotice notice(String ord, String title) {
    return new BidChangeNotice(
        ord,
        LocalDateTime.of(2026, 11, 10, 10, 0),
        LocalDateTime.of(2026, 11, 10, 11, 0),
        100L,
        200L,
        title,
        LocalDateTime.of(2026, 10, 16, 10, 0),
        "{}");
  }

  private void recordCalls() {
    when(mapper.countOrds(BID_NO))
        .thenAnswer(
            call -> {
              events.add("차수 세기(트랜잭션 " + (inTransaction ? "안" : "밖") + ")");
              return 2;
            });
    when(mapper.lockBid(BID_NO))
        .thenAnswer(
            call -> {
              events.add("잠금(트랜잭션 " + (inTransaction ? "안" : "밖") + ")");
              return BID_NO;
            });
    when(mapper.findActiveNotices(BID_NO))
        .thenAnswer(
            call -> {
              events.add("차수 읽기(트랜잭션 " + (inTransaction ? "안" : "밖") + ")");
              return List.of(notice("000", "앞"), notice("001", "뒤"));
            });
    when(attachmentNames.read(any())).thenReturn(List.of());
    doAnswer(
            call -> {
              events.add("저장(트랜잭션 " + (inTransaction ? "안" : "밖") + ")");
              return null;
            })
        .when(saver)
        .save(anyString(), anyList());
  }

  // ---- 9. 호출 순서 ----

  @Test
  void 차수를_센_뒤_트랜잭션을_열고_잠금_읽기_저장_순서로_부르고_커밋한다() {
    recordCalls();

    updater.update(BID_NO);

    assertThat(events)
        .containsExactly("차수 세기(트랜잭션 밖)", "시작", "잠금(트랜잭션 안)", "차수 읽기(트랜잭션 안)", "저장(트랜잭션 안)", "커밋");
  }

  // ---- 4. 차수가 하나 이하 ----

  @ParameterizedTest(name = "차수가 {0}개면 잠그지도 읽지도 저장하지도 않는다")
  @ValueSource(ints = {0, 1})
  void 차수가_하나_이하면_아무것도_잠그거나_읽거나_저장하지_않는다(int count) {
    when(mapper.countOrds(BID_NO)).thenReturn(count);

    updater.update(BID_NO);

    verify(mapper).countOrds(BID_NO);
    verifyNoInteractions(saver, attachmentNames);
    verifyNoMoreInteractions(mapper);
  }
}
