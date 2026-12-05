package com.ssafy.bidalarm.prespec.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.global.parse.G2bValues;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.dto.PreSpecRawValues;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** 사전규격 raw_json에서 첨부(specDocFileUrl1~5)·납품 일수·납품기한을 읽는다. FR-PRESPEC-01.3 */
@Component
public class PreSpecRawReader {

  private static final Logger log = LoggerFactory.getLogger(PreSpecRawReader.class);
  private static final int MAX_ATTACHMENTS = 5;
  private static final Pattern DIGITS = Pattern.compile("[0-9]+");
  private static final DateTimeFormatter DEADLINE_FORMAT =
      DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);

  private final ObjectMapper objectMapper;

  public PreSpecRawReader(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public PreSpecRawValues read(CleanedPreSpec row) {
    JsonNode root = parse(row);
    if (root == null) {
      return new PreSpecRawValues(List.of(), null, null);
    }
    List<BidAttachment> attachments = new ArrayList<>();
    for (int n = 1; n <= MAX_ATTACHMENTS; n++) {
      String url = text(root, "specDocFileUrl" + n);
      if (url != null) {
        attachments.add(new BidAttachment(null, url));
      }
    }
    return new PreSpecRawValues(
        attachments, deliveryDays(text(root, "dlvrDaynum")), deadline(text(root, "dlvrTmlmtDt")));
  }

  private JsonNode parse(CleanedPreSpec row) {
    try {
      if (row.rawJson() != null) {
        JsonNode root = objectMapper.readTree(row.rawJson());
        if (root != null && root.isObject()) {
          return root;
        }
      }
    } catch (JsonProcessingException e) {
      // 깨진 JSON도 객체가 아닌 값과 같이 아래 경고 한 줄로 남긴다
    }
    log.warn("사전규격 raw_json을 읽을 수 없음 preSpecNo={}", row.preSpecNo());
    return null;
  }

  private static Integer deliveryDays(String value) {
    if (value == null || !DIGITS.matcher(value).matches()) {
      return null;
    }
    try {
      int days = Integer.parseInt(value);
      return days > 0 ? days : null;
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private static LocalDateTime deadline(String value) {
    if (value == null) {
      return null;
    }
    try {
      return LocalDateTime.parse(value, DEADLINE_FORMAT);
    } catch (DateTimeParseException e) {
      return null;
    }
  }

  private static String text(JsonNode root, String field) {
    JsonNode node = root.get(field);
    return node != null && node.isTextual() ? G2bValues.text(node.asText()) : null;
  }
}
