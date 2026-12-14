package com.ssafy.bidalarm.global.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;
import java.io.StringReader;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.springframework.web.client.RestClient;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/** 조달청 개찰결과 Client (getOpengResultListInfoOpengCompt). 투찰 업체 번호 목록과 개찰 줄 목록을 돌려준다. */
public class G2bAwardClient {

  public static final String DEFAULT_BASE_URL =
      "https://apis.data.go.kr/1230000/as/ScsbidInfoService";

  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final String OK = "00";
  private static final int NUM_OF_ROWS = 100;

  private final RestClient restClient;
  private final String baseUrl;
  private final String serviceKey;

  public G2bAwardClient(RestClient.Builder builder, String baseUrl, String serviceKey) {
    this.restClient = builder.build();
    this.baseUrl = baseUrl;
    this.serviceKey = serviceKey;
  }

  public String baseUrl() {
    return baseUrl;
  }

  /** 공고의 투찰 업체 사업자번호(하이픈 없는 10자리) 목록. 나온 순서, 중복 없음. */
  public List<String> fetchBidderBiznos(String bidNo) {
    if (serviceKey == null || serviceKey.isEmpty()) {
      throw new G2bConfigException("조달청 서비스키(DATA_GO_KR_SERVICE_KEY)가 없습니다.");
    }
    Set<String> biznos = new LinkedHashSet<>();
    int pageNo = 1;
    int totalCount;
    do {
      JsonNode body = fetchBody(bidNo, pageNo);
      totalCount = body.path("totalCount").asInt();
      JsonNode items = body.get("items");
      if (items != null && items.isArray()) {
        items.forEach(item -> addBizno(biznos, item.path("prcbdrBizno")));
      } else if (items != null && items.isObject()) {
        addBizno(biznos, items.path("prcbdrBizno"));
      }
      pageNo++;
    } while ((long) (pageNo - 1) * NUM_OF_ROWS < totalCount);
    return List.copyOf(biznos);
  }

  /** 공고의 개찰결과 줄 목록. 나온 순서 그대로, 값은 가공하지 않는다. */
  public List<G2bOpeningRow> fetchOpeningRows(String bidNo) {
    if (serviceKey == null || serviceKey.isEmpty()) {
      throw new G2bConfigException("조달청 서비스키(DATA_GO_KR_SERVICE_KEY)가 없습니다.");
    }
    List<G2bOpeningRow> rows = new ArrayList<>();
    int pageNo = 1;
    int totalCount;
    do {
      JsonNode body = fetchBody(bidNo, pageNo);
      totalCount = body.path("totalCount").asInt();
      JsonNode items = body.get("items");
      if (items != null && items.isArray()) {
        items.forEach(item -> rows.add(toRow(item)));
      } else if (items != null && items.isObject()) {
        rows.add(toRow(items));
      }
      pageNo++;
    } while ((long) (pageNo - 1) * NUM_OF_ROWS < totalCount);
    return List.copyOf(rows);
  }

  private static G2bOpeningRow toRow(JsonNode item) {
    return new G2bOpeningRow(
        text(item, "opengRank"),
        text(item, "prcbdrNm"),
        text(item, "prcbdrBizno"),
        text(item, "bidprcAmt"),
        text(item, "bidprcrt"),
        text(item, "rmrk"),
        text(item, "bidNtceOrd"),
        text(item, "rbidNo"));
  }

  private static String text(JsonNode item, String field) {
    JsonNode node = item.path(field);
    return node.isNull() || node.isMissingNode() ? null : node.asText();
  }

  private static void addBizno(Set<String> biznos, JsonNode node) {
    if (node.isNull() || node.isMissingNode()) {
      return;
    }
    String digits = node.asText().replace("-", "");
    if (digits.matches("[0-9]{10}")) {
      biznos.add(digits);
    }
  }

  private JsonNode fetchBody(String bidNo, int pageNo) {
    String encodedKey = encode(serviceKey);
    // 키를 한 번만 인코딩한 문자열을 URI.create로 그대로 쓴다 (UriBuilder의 이중 인코딩 방지).
    URI uri =
        URI.create(
            baseUrl
                + "/getOpengResultListInfoOpengCompt?type=json&numOfRows="
                + NUM_OF_ROWS
                + "&pageNo="
                + pageNo
                + "&bidNtceNo="
                + encode(bidNo)
                + "&ServiceKey="
                + encodedKey);
    String body;
    try {
      body = restClient.get().uri(uri).retrieve().body(String.class);
    } catch (RuntimeException e) {
      // 원래 예외 메시지에는 키가 든 URL이 있을 수 있어 키를 가린 새 예외를 원인으로 붙인다.
      String masked = mask(String.valueOf(e.getMessage()), encodedKey);
      throw new G2bCallException(
          "조달청 호출 실패: " + e.getClass().getSimpleName(),
          new RuntimeException(e.getClass().getSimpleName() + ": " + masked));
    }
    return parse(body);
  }

  private static String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
  }

  private String mask(String text, String encodedKey) {
    return text.replace(encodedKey, "***").replace(serviceKey, "***");
  }

  private static JsonNode parse(String body) {
    if (body == null || body.isBlank()) {
      throw new G2bCallException("조달청 응답 본문이 비어 있습니다.", null);
    }
    String text = body.trim();
    if (text.startsWith("<")) {
      throw xmlError(text);
    }
    JsonNode root;
    try {
      root = MAPPER.readTree(text);
    } catch (Exception e) {
      throw new G2bCallException("조달청 응답이 JSON이 아닙니다.", null);
    }
    JsonNode header = root.at("/response/header");
    String code = header.path("resultCode").asText(null);
    if (code == null) {
      header = errorHeader(root);
      code = header.path("resultCode").asText(null);
    }
    if (code == null) {
      throw new G2bCallException("조달청 응답에 header가 없습니다.", null);
    }
    if (!OK.equals(code)) {
      throw new G2bApiException(code, header.path("resultMsg").asText(""));
    }
    JsonNode bodyNode = root.at("/response/body");
    if (!bodyNode.isObject()) {
      throw new G2bCallException("조달청 응답에 body가 없습니다.", null);
    }
    return bodyNode;
  }

  // 오류 응답은 맨 바깥 필드 이름이 response가 아닐 수 있다 (예: nkoneps.com.response.ResponseError).
  private static JsonNode errorHeader(JsonNode root) {
    for (JsonNode child : root) {
      JsonNode header = child.path("header");
      if (header.isObject()) {
        return header;
      }
    }
    return MissingNode.getInstance();
  }

  private static RuntimeException xmlError(String xml) {
    try {
      DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      Document doc = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
      NodeList codes = doc.getElementsByTagName("returnReasonCode");
      if (codes.getLength() > 0) {
        NodeList msgs = doc.getElementsByTagName("returnAuthMsg");
        String msg = msgs.getLength() > 0 ? msgs.item(0).getTextContent() : "";
        return new G2bApiException(codes.item(0).getTextContent().trim(), msg);
      }
    } catch (Exception e) {
      // XML이 아니거나 읽을 수 없음: 아래 호출 예외로 처리
    }
    return new G2bCallException("조달청 응답이 JSON이 아닙니다.", null);
  }
}
