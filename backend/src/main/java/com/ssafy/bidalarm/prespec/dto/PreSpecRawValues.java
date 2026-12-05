package com.ssafy.bidalarm.prespec.dto;

import com.ssafy.bidalarm.bid.dto.BidAttachment;
import java.time.LocalDateTime;
import java.util.List;

/** raw_json에서 읽은 값 (첨부·사업 기간). FR-PRESPEC-01.2 */
public record PreSpecRawValues(
    List<BidAttachment> attachments, Integer deliveryDays, LocalDateTime deliveryDeadline) {}
