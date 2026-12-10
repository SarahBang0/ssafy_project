package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.ai.client.AiCallException;
import com.ssafy.bidalarm.ai.client.AiChangeNote;
import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.bid.domain.BidChangeNoteInput;
import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import com.ssafy.bidalarm.bid.mapper.BidChangeNoteMapper;
import com.ssafy.bidalarm.bid.mapper.BidChangeReadMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 공고 한 차수의 변경 해설을 만들어 저장한다. FR-AI-06.3 */
@Service
public class BidChangeNoteService {

  private static final Logger log = LoggerFactory.getLogger(BidChangeNoteService.class);

  private final BidChangeNoteMapper noteMapper;
  private final BidChangeMapper changeMapper;
  private final BidChangeReadMapper readMapper;
  private final BidChangeNoteInputBuilder inputBuilder;
  private final AiClient aiClient;
  private final Clock clock;
  private final BidChangeTimelineAssembler assembler = new BidChangeTimelineAssembler();

  public BidChangeNoteService(
      BidChangeNoteMapper noteMapper,
      BidChangeMapper changeMapper,
      BidChangeReadMapper readMapper,
      BidChangeNoteInputBuilder inputBuilder,
      AiClient aiClient,
      Clock clock) {
    this.noteMapper = noteMapper;
    this.changeMapper = changeMapper;
    this.readMapper = readMapper;
    this.inputBuilder = inputBuilder;
    this.aiClient = aiClient;
    this.clock = clock;
  }

  public BidChangeNoteResult make(String bidNo, String bidOrd) {
    try {
      if (noteMapper.exists(bidNo, bidOrd)) {
        return BidChangeNoteResult.EXISTS;
      }
      Optional<BidChangeNoteInput> input =
          assembler.assemble(changeMapper.findByBidNo(bidNo), readMapper.findOrds(bidNo)).stream()
              .filter(s -> bidOrd.equals(s.bidNoticeOrd()))
              .findFirst()
              .flatMap(inputBuilder::build);
      if (input.isEmpty()) {
        return BidChangeNoteResult.NOT_TARGET;
      }
      AiChangeNote note = aiClient.changeNote(bidNo, bidOrd, input.get());
      String text = note == null || note.text() == null ? "" : note.text().strip();
      if (text.isEmpty()) {
        log.warn("변경 해설 글이 비었어요: bidNo={}", bidNo);
        return BidChangeNoteResult.FAILED;
      }
      int inserted = noteMapper.insertIgnore(bidNo, bidOrd, text, LocalDateTime.now(clock));
      return inserted == 1 ? BidChangeNoteResult.SAVED : BidChangeNoteResult.EXISTS;
    } catch (AiCallException e) {
      log.warn("변경 해설 만들기 실패: bidNo={}, code={}", bidNo, e.code());
      return BidChangeNoteResult.FAILED;
    } catch (RuntimeException e) {
      log.warn("변경 해설 만들기 실패: bidNo={}, error={}", bidNo, e.getClass().getSimpleName());
      return BidChangeNoteResult.FAILED;
    }
  }
}
