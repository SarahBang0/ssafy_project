package com.ssafy.bidalarm.ai.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.domain.BidChangeNoteInput;
import com.ssafy.bidalarm.bid.domain.BidSummaryInput;
import java.io.IOException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** AI 서버 호출. FR-AI-01.6 */
public class AiClient {

  private static final Logger log = LoggerFactory.getLogger(AiClient.class);

  private final RestClient restClient;
  private final AiClientProperties properties;
  private final ObjectMapper objectMapper;

  public AiClient(
      RestClient.Builder builder, AiClientProperties properties, ObjectMapper objectMapper) {
    this.restClient = builder.build();
    this.properties = properties;
    this.objectMapper = objectMapper;
  }

  public AiAnswer ask(String targetType, String targetNo, String question) {
    if (isBlank(properties.baseUrl()) || isBlank(properties.internalKey())) {
      log.warn("AI 서버 설정이 비어 있어요");
      throw new AiCallException(AiErrorCode.AI_UNAVAILABLE);
    }
    Response response = send(targetType, targetNo, question);
    int status = response.status();
    if (status / 100 == 2) {
      return parseAnswer(response.body());
    }
    throw failure(status, response.body());
  }

  /** FR-PRESPEC-02.5: POST /checklist. */
  public AiChecklist checklist(String preSpecNo) {
    if (isBlank(properties.baseUrl()) || isBlank(properties.internalKey())) {
      log.warn("AI 서버 설정이 비어 있어요");
      throw new AiCallException(AiErrorCode.AI_UNAVAILABLE);
    }
    Response response = post("/checklist", Map.of("preSpecNo", preSpecNo));
    int status = response.status();
    if (status / 100 == 2) {
      return parseChecklist(response.body());
    }
    throw failure(status, response.body());
  }

  /** FR-BID-06.8: POST /qualification. */
  public AiQualification qualification(
      String bidNo, Map<String, Object> profile, Map<String, Object> serverJudgement) {
    if (isBlank(properties.baseUrl()) || isBlank(properties.internalKey())) {
      log.warn("AI 서버 설정이 비어 있어요");
      throw new AiCallException(AiErrorCode.AI_UNAVAILABLE);
    }
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("bidNo", bidNo);
    payload.put("profile", profile);
    payload.put("serverJudgement", serverJudgement);
    Response response = post("/qualification", payload);
    int status = response.status();
    if (status / 100 == 2) {
      return parseQualification(response.body());
    }
    throw failure(status, response.body());
  }

  /** FR-AI-02.3: POST /summary. */
  public AiSummary summary(String bidNo, String bidOrd, BidSummaryInput input) {
    if (isBlank(properties.baseUrl()) || isBlank(properties.internalKey())) {
      log.warn("AI 서버 설정이 비어 있어요");
      throw new AiCallException(AiErrorCode.AI_UNAVAILABLE);
    }
    Map<String, Object> fields = new LinkedHashMap<>();
    fields.put("qualification", input.qualification());
    fields.put("amount", input.amount());
    fields.put("amountText", input.amountText());
    fields.put("evaluation", input.evaluation());
    fields.put("schedule", input.schedule());
    fields.put("closeText", input.closeText());
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("bidNo", bidNo);
    payload.put("bidOrd", bidOrd);
    payload.put("fields", fields);
    Response response = post("/summary", payload);
    int status = response.status();
    if (status / 100 == 2) {
      return parseSummary(response.body());
    }
    throw failure(status, response.body());
  }

  /** FR-AI-06.3: POST /change-note. */
  public AiChangeNote changeNote(String bidNo, String bidOrd, BidChangeNoteInput input) {
    if (isBlank(properties.baseUrl()) || isBlank(properties.internalKey())) {
      log.warn("AI 서버 설정이 비어 있어요");
      throw new AiCallException(AiErrorCode.AI_UNAVAILABLE);
    }
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("bidNo", bidNo);
    payload.put("bidOrd", bidOrd);
    payload.put("facts", input.facts());
    payload.put("addedFiles", input.addedFiles());
    Response response = post("/change-note", payload);
    int status = response.status();
    if (status / 100 == 2) {
      return parseChangeNote(response.body());
    }
    throw failure(status, response.body());
  }

  private AiChangeNote parseChangeNote(byte[] body) {
    try {
      JsonNode root = objectMapper.readTree(body);
      JsonNode text = root == null ? null : root.get("text");
      if (text == null || !text.isTextual()) {
        log.warn("AI 서버 응답 형식이 올바르지 않아요");
        throw new AiCallException(AiErrorCode.AI_FAILED);
      }
      return new AiChangeNote(text.asText());
    } catch (IOException e) {
      log.warn("AI 서버 응답 형식이 올바르지 않아요");
      throw new AiCallException(AiErrorCode.AI_FAILED);
    }
  }

  private AiSummary parseSummary(byte[] body) {
    try {
      JsonNode root = objectMapper.readTree(body);
      JsonNode lines = root == null ? null : root.get("lines");
      if (lines == null || !lines.isArray()) {
        return malformedSummary();
      }
      List<String> list = new ArrayList<>();
      for (JsonNode line : lines) {
        if (!line.isTextual()) {
          return malformedSummary();
        }
        list.add(line.asText());
      }
      return new AiSummary(list);
    } catch (IOException e) {
      return malformedSummary();
    }
  }

  private static AiSummary malformedSummary() {
    log.warn("AI 서버 응답 형식이 올바르지 않아요");
    throw new AiCallException(AiErrorCode.AI_FAILED);
  }

  private record Response(int status, byte[] body) {}

  private Response send(String targetType, String targetNo, String question) {
    Map<String, String> payload = new LinkedHashMap<>();
    payload.put("targetType", targetType);
    payload.put("targetNo", targetNo);
    payload.put("question", question);
    return post("/ask", payload);
  }

  private Response post(String path, Map<String, ?> payload) {
    try {
      return restClient
          .post()
          .uri(properties.baseUrl() + path)
          .header("X-Internal-Key", properties.internalKey())
          .contentType(MediaType.APPLICATION_JSON)
          .body(objectMapper.writeValueAsBytes(payload))
          .exchange(
              (request, res) ->
                  new Response(res.getStatusCode().value(), res.getBody().readAllBytes()));
    } catch (JsonProcessingException e) {
      log.warn("AI 서버 요청을 만들지 못했어요");
      throw new AiCallException(AiErrorCode.AI_FAILED);
    } catch (RestClientException e) {
      Throwable cause = e.getCause() != null ? e.getCause() : e;
      log.warn("AI 서버 호출 실패: {}", cause.getClass().getSimpleName());
      throw new AiCallException(
          isReadTimeout(e) ? AiErrorCode.AI_TIMEOUT : AiErrorCode.AI_UNAVAILABLE);
    }
  }

  private static boolean isReadTimeout(Throwable error) {
    for (Throwable c = error; c != null; c = c.getCause()) {
      if (c instanceof HttpConnectTimeoutException) {
        return false;
      }
      if (c instanceof HttpTimeoutException || c instanceof java.net.SocketTimeoutException) {
        return true;
      }
    }
    return false;
  }

  private AiCallException failure(int status, byte[] body) {
    if (status == 404) {
      return new AiCallException(AiErrorCode.TARGET_NOT_FOUND);
    }
    if (status / 100 == 5) {
      log.warn("AI 서버 오류 응답: status={}", status);
      boolean aiFailed = "AI_FAILED".equals(bodyCode(body));
      return new AiCallException(aiFailed ? AiErrorCode.AI_FAILED : AiErrorCode.AI_UNAVAILABLE);
    }
    if (status == 401) {
      log.warn("AI 서버 키 거절: status=401");
    } else {
      log.warn("AI 서버 요청 거절: status={}", status);
    }
    return new AiCallException(AiErrorCode.AI_FAILED);
  }

  private String bodyCode(byte[] body) {
    try {
      JsonNode code = objectMapper.readTree(body).get("code");
      return code != null && code.isTextual() ? code.asText() : null;
    } catch (IOException e) {
      return null;
    }
  }

  private AiAnswer parseAnswer(byte[] body) {
    try {
      JsonNode root = objectMapper.readTree(body);
      JsonNode answer = root == null ? null : root.get("answer");
      if (answer == null || !answer.isTextual()) {
        return malformed();
      }
      List<AiCitation> citations = new ArrayList<>();
      JsonNode list = root.get("citations");
      if (list != null && list.isArray()) {
        for (JsonNode c : list) {
          citations.add(
              new AiCitation(
                  c.path("n").asInt(), text(c, "title"), text(c, "location"), text(c, "url")));
        }
      }
      return new AiAnswer(
          answer.asText(), citations, text(root, "notice"), text(root, "docNotice"));
    } catch (IOException e) {
      return malformed();
    }
  }

  private AiChecklist parseChecklist(byte[] body) {
    try {
      JsonNode root = objectMapper.readTree(body);
      JsonNode sections = root == null ? null : root.get("sections");
      if (sections == null || !sections.isArray()) {
        return malformedChecklist();
      }
      List<AiChecklist.Section> sectionList = new ArrayList<>();
      for (JsonNode s : sections) {
        List<String> items = new ArrayList<>();
        for (JsonNode item : s.path("items")) {
          items.add(item.asText());
        }
        sectionList.add(new AiChecklist.Section(text(s, "name"), items));
      }
      List<AiCitation> citations = new ArrayList<>();
      JsonNode list = root.get("citations");
      if (list != null && list.isArray()) {
        for (JsonNode c : list) {
          citations.add(
              new AiCitation(
                  c.path("n").asInt(), text(c, "title"), text(c, "location"), text(c, "url")));
        }
      }
      return new AiChecklist(sectionList, citations, text(root, "notice"), text(root, "docNotice"));
    } catch (IOException e) {
      return malformedChecklist();
    }
  }

  private AiQualification parseQualification(byte[] body) {
    try {
      JsonNode root = objectMapper.readTree(body);
      JsonNode items = root == null ? null : root.get("items");
      if (items == null || !items.isArray()) {
        return malformedQualification();
      }
      List<AiQualification.Item> itemList = new ArrayList<>();
      for (JsonNode i : items) {
        List<Integer> refs = new ArrayList<>();
        for (JsonNode n : i.path("citations")) {
          refs.add(n.asInt());
        }
        itemList.add(
            new AiQualification.Item(
                text(i, "name"),
                text(i, "requirement"),
                text(i, "companyValue"),
                text(i, "status"),
                refs));
      }
      List<AiCitation> citations = new ArrayList<>();
      JsonNode list = root.get("citations");
      if (list != null && list.isArray()) {
        for (JsonNode c : list) {
          citations.add(
              new AiCitation(
                  c.path("n").asInt(), text(c, "title"), text(c, "location"), text(c, "url")));
        }
      }
      return new AiQualification(
          itemList, citations, text(root, "notice"), text(root, "docNotice"));
    } catch (IOException e) {
      return malformedQualification();
    }
  }

  private static AiQualification malformedQualification() {
    log.warn("AI 서버 응답 형식이 올바르지 않아요");
    throw new AiCallException(AiErrorCode.AI_FAILED);
  }

  private static AiChecklist malformedChecklist() {
    log.warn("AI 서버 응답 형식이 올바르지 않아요");
    throw new AiCallException(AiErrorCode.AI_FAILED);
  }

  private static AiAnswer malformed() {
    log.warn("AI 서버 응답 형식이 올바르지 않아요");
    throw new AiCallException(AiErrorCode.AI_FAILED);
  }

  private static String text(JsonNode node, String field) {
    JsonNode value = node.get(field);
    return value == null || value.isNull() ? null : value.asText();
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }
}
