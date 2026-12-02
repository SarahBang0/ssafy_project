package com.ssafy.bidalarm.global.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;
import java.io.StringReader;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.springframework.web.client.RestClient;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/** 조달청 사전규격 목록 Client (getPublicPrcureThngInfoServc). */
public class G2bPreSpecClient {

  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final String OK = "00";

  private final RestClient restClient;
  private final String baseUrl;
  private final String serviceKey;

  public static final String DEFAULT_BASE_URL =
      "https://apis.data.go.kr/1230000/ao/HrcspSsstndrdInfoService";

  public G2bPreSpecClient(RestClient.Builder builder, String baseUrl, String serviceKey) {
    this.restClient = builder.build();
    this.baseUrl = baseUrl;
    this.serviceKey = serviceKey;
  }

  public String baseUrl() {
    return baseUrl;
  }

  /** 한 쪽 조회. inqryBgnDt·inqryEndDt는 YYYYMMDDHHMM. */
  public G2bPreSpecPage fetchPage(String inqryBgnDt, String inqryEndDt, int pageNo, int numOfRows) {
    if (serviceKey == null || serviceKey.isEmpty()) {
      throw new G2bConfigException("조달청 서비스키(DATA_GO_KR_SERVICE_KEY)가 없습니다.");
    }
    String encodedKey = encode(serviceKey);
    // 키를 한 번만 인코딩한 문자열을 URI.create로 그대로 쓴다 (UriBuilder의 이중 인코딩 방지).
    URI uri =
        URI.create(
            baseUrl
                + "/getPublicPrcureThngInfoServc?inqryDiv=1&type=json&numOfRows="
                + numOfRows
                + "&pageNo="
                + pageNo
                + "&inqryBgnDt="
                + encode(inqryBgnDt)
                + "&inqryEndDt="
                + encode(inqryEndDt)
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

  private static G2bPreSpecPage parse(String body) {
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
    return new G2bPreSpecPage(
        code,
        bodyNode.path("totalCount").asInt(),
        bodyNode.path("pageNo").asInt(),
        bodyNode.path("numOfRows").asInt(),
        preSpecs(bodyNode.get("items")));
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

  private static List<G2bPreSpec> preSpecs(JsonNode items) {
    List<G2bPreSpec> list = new ArrayList<>();
    if (items == null) {
      return list;
    }
    if (items.isArray()) {
      items.forEach(item -> list.add(preSpec(item)));
    } else if (items.isObject()) {
      list.add(preSpec(items));
    }
    return list;
  }

  private static G2bPreSpec preSpec(JsonNode item) {
    Map<String, String> fields = new LinkedHashMap<>();
    item.fields()
        .forEachRemaining(
            e -> fields.put(e.getKey(), e.getValue().isNull() ? null : e.getValue().asText()));
    return new G2bPreSpec(fields, item.toString());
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
