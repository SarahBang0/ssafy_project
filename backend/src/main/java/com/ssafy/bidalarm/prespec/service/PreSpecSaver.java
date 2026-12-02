package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.mapper.PreSpecMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PreSpecSaver {

  private static final Logger log = LoggerFactory.getLogger(PreSpecSaver.class);

  private final PreSpecMapper mapper;
  private final Clock clock;

  public PreSpecSaver(PreSpecMapper mapper, Clock clock) {
    this.mapper = mapper;
    this.clock = clock;
  }

  @Transactional
  public PreSpecSaveResult save(List<CleanedPreSpec> preSpecs) {
    LocalDateTime collectedAt = LocalDateTime.now(clock);
    int saved = 0;
    int skipped = 0;
    int inserted = 0;
    int updated = 0;
    int index = 0;
    for (CleanedPreSpec preSpec : preSpecs) {
      index++;
      if (!preSpec.hasRequired()) {
        skipped++;
        log.warn(
            "필수값이 없는 사전규격을 건너뜀: {}",
            preSpec.preSpecNo() != null ? preSpec.preSpecNo() : "목록 순번 " + index);
        continue;
      }
      Optional<CleanedPreSpec> existing = mapper.findCleanedByNo(preSpec.preSpecNo());
      if (existing.isEmpty()) {
        inserted++;
      } else if (!existing.get().withoutRawJson().equals(comparable(preSpec, existing.get()))) {
        updated++;
      }
      mapper.upsert(preSpec, collectedAt);
      saved++;
    }
    return new PreSpecSaveResult(saved, skipped, inserted, updated);
  }

  /** 새 값의 bid_notice_nos가 NULL이면 DB가 기존 값을 지키므로 그 칸은 기존 값으로 맞춰 비교한다. */
  private CleanedPreSpec comparable(CleanedPreSpec preSpec, CleanedPreSpec existing) {
    CleanedPreSpec base = preSpec.withoutRawJson();
    return preSpec.bidNoticeNos() == null ? base.withBidNoticeNos(existing.bidNoticeNos()) : base;
  }
}
