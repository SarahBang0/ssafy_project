package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.CleanedLicenseLimit;
import com.ssafy.bidalarm.bid.domain.CleanedLimits;
import com.ssafy.bidalarm.bid.domain.CleanedRegionLimit;
import com.ssafy.bidalarm.bid.mapper.LimitMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 정제한 지역·면허 제한을 저장한다 (FR-DATA-07.4). */
@Service
public class LimitSaver {

  private static final Logger log = LoggerFactory.getLogger(LimitSaver.class);

  private final Clock clock;
  private final LimitMapper mapper;

  public LimitSaver(Clock clock, LimitMapper mapper) {
    this.clock = clock;
    this.mapper = mapper;
  }

  /** 공고 차수·종류마다 저장된 행과 비교해 같으면 그대로 두고, 다르면 그 묶음을 지우고 새로 넣는다. */
  @Transactional
  public LimitSaveResult save(CleanedLimits limits) {
    LocalDateTime now = LocalDateTime.now(clock);
    Counts regions =
        saveKind(
            "지역",
            limits.regions(),
            CleanedRegionLimit::bidNo,
            CleanedRegionLimit::bidOrd,
            r -> r.limitNo() != null,
            r -> List.of(r.limitNo()),
            mapper::findRegions,
            (key, rows) -> {
              mapper.deleteRegions(key.get(0), key.get(1));
              if (!rows.isEmpty()) {
                mapper.insertRegions(rows, now);
              }
            });
    Counts licenses =
        saveKind(
            "면허",
            limits.licenses(),
            CleanedLicenseLimit::bidNo,
            CleanedLicenseLimit::bidOrd,
            l -> l.groupNo() != null && l.limitNo() != null,
            l -> List.of(l.groupNo(), l.limitNo()),
            mapper::findLicenses,
            (key, rows) -> {
              mapper.deleteLicenses(key.get(0), key.get(1));
              if (!rows.isEmpty()) {
                mapper.insertLicenses(rows, now);
              }
            });
    return new LimitSaveResult(
        regions.inserted + licenses.inserted,
        regions.updated + licenses.updated,
        regions.skipped + licenses.skipped);
  }

  private static class Counts {
    int inserted;
    int updated;
    int skipped;
  }

  private <T> Counts saveKind(
      String kind,
      List<T> rows,
      Function<T, String> bidNo,
      Function<T, String> bidOrd,
      Predicate<T> hasSeq,
      Function<T, List<Object>> seqKey,
      Function<List<String>, List<T>> finder,
      BiConsumer<List<String>, List<T>> replacer) {
    Counts counts = new Counts();
    // 공고 차수 -> (순번 -> 행). 같은 순번이 또 오면 나중 값이 남는다.
    Map<List<String>, Map<List<Object>, T>> groups = new LinkedHashMap<>();
    HashSet<List<String>> blocked = new HashSet<>();
    for (int i = 0; i < rows.size(); i++) {
      T row = rows.get(i);
      if (bidNo.apply(row) == null || bidOrd.apply(row) == null) {
        counts.skipped++;
        log.warn(
            "{} 제한 필수값 없음, 건너뜀: 공고번호={}",
            kind,
            bidNo.apply(row) == null ? "순번 " + i : bidNo.apply(row));
        continue;
      }
      List<String> key = List.of(bidNo.apply(row), bidOrd.apply(row));
      if (!hasSeq.test(row)) {
        counts.skipped++;
        blocked.add(key);
        log.warn("{} 제한 순번 없음, 이 공고 차수는 바꾸지 않음: 공고번호={}", kind, key.get(0));
        continue;
      }
      groups.computeIfAbsent(key, k -> new LinkedHashMap<>()).put(seqKey.apply(row), row);
    }
    groups.keySet().removeAll(blocked);
    if (groups.isEmpty()) {
      return counts;
    }

    List<String> bidNos = groups.keySet().stream().map(k -> k.get(0)).distinct().toList();
    Map<List<String>, List<T>> stored = new HashMap<>();
    for (T row : finder.apply(bidNos)) {
      stored
          .computeIfAbsent(List.of(bidNo.apply(row), bidOrd.apply(row)), k -> new ArrayList<>())
          .add(row);
    }
    groups.forEach(
        (key, byseq) -> {
          List<T> received = new ArrayList<>(byseq.values());
          List<T> old = stored.get(key);
          if (old == null) {
            counts.inserted++;
          } else if (new HashSet<>(old).equals(new HashSet<>(received))) {
            return;
          } else {
            counts.updated++;
          }
          replacer.accept(key, received);
        });
    return counts;
  }
}
