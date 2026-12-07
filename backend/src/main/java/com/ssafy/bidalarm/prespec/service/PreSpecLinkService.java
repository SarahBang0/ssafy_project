package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.prespec.domain.LinkedWatch;
import com.ssafy.bidalarm.prespec.mapper.PreSpecLinkMapper;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** 찜한 사전규격 행에 본공고 bid_no를 채우고 보드 단계를 옮긴다. FR-DATA-10.2 */
@Service
public class PreSpecLinkService {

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
    throw new UnsupportedOperationException("FR-DATA-10.2 미구현");
  }
}
