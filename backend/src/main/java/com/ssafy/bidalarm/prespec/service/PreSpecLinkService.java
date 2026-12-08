package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.prespec.domain.FirstNoticedAt;
import com.ssafy.bidalarm.prespec.domain.LinkTarget;
import com.ssafy.bidalarm.prespec.domain.LinkedWatch;
import com.ssafy.bidalarm.prespec.mapper.PreSpecLinkMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** 찜한 사전규격 행에 본공고 bid_no를 채우고 보드 단계를 옮긴다. FR-DATA-10.2 */
@Service
public class PreSpecLinkService {

  private static final Logger log = LoggerFactory.getLogger(PreSpecLinkService.class);

  private final PreSpecLinkMapper mapper;
  private final PreSpecNoticePicker picker;
  private final TransactionTemplate transactionTemplate;

  public PreSpecLinkService(
      PreSpecLinkMapper mapper,
      PreSpecNoticePicker picker,
      TransactionTemplate transactionTemplate) {
    this.mapper = mapper;
    this.picker = picker;
    this.transactionTemplate = transactionTemplate;
  }

  public List<LinkedWatch> link() {
    List<LinkedWatch> linked = new ArrayList<>();
    for (LinkTarget target : mapper.findTargets()) {
      List<String> candidates = PreSpecNoticePicker.candidates(target.bidNoticeNos());
      if (candidates.isEmpty()) {
        continue;
      }
      Map<String, LocalDateTime> firstNoticedAt = new HashMap<>();
      for (FirstNoticedAt f : mapper.findFirstNoticedAt(candidates)) {
        firstNoticedAt.put(f.bidNo(), f.noticedAt());
      }
      Optional<String> picked = picker.pick(target.bidNoticeNos(), firstNoticedAt);
      if (picked.isEmpty()) {
        continue;
      }
      String bidNo = picked.get();
      try {
        Boolean done =
            transactionTemplate.execute(
                status ->
                    mapper.countWatch(target.companyId(), bidNo) == 0
                        && mapper.link(target.watchId(), bidNo) == 1);
        if (Boolean.TRUE.equals(done)) {
          linked.add(
              new LinkedWatch(target.watchId(), target.companyId(), bidNo, target.preSpecNo()));
        }
      } catch (DataIntegrityViolationException e) {
        log.warn("사전규격 연결 건너뜀 watchId={} bidNo={}: {}", target.watchId(), bidNo, e.getMessage());
      }
    }
    return linked;
  }
}
