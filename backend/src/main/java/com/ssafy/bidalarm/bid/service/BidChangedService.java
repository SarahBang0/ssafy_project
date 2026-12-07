package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.dto.ChangedBidsResponse;
import com.ssafy.bidalarm.bid.mapper.BidChangeReadMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/** 「변경됨」 따로 묻기. FR-BID-05.4 */
@Service
public class BidChangedService {

  private static final int MAX_BID_NOS = 100;
  private static final int MAX_BID_NO_LENGTH = 20;

  private final BidChangeReadMapper readMapper;

  public BidChangedService(BidChangeReadMapper readMapper) {
    this.readMapper = readMapper;
  }

  public ChangedBidsResponse find(String bidNos) {
    if (bidNos == null || bidNos.isBlank()) {
      return new ChangedBidsResponse(List.of());
    }
    Set<String> requested = new LinkedHashSet<>();
    Arrays.stream(bidNos.split(","))
        .map(String::strip)
        .filter(s -> !s.isEmpty() && s.length() <= MAX_BID_NO_LENGTH)
        .map(String::toUpperCase)
        .forEach(requested::add);
    if (requested.isEmpty()) {
      return new ChangedBidsResponse(List.of());
    }
    if (requested.size() > MAX_BID_NOS) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    Set<String> changed = new HashSet<>(readMapper.findChangedBidNos(List.copyOf(requested)));
    return new ChangedBidsResponse(requested.stream().filter(changed::contains).toList());
  }
}
