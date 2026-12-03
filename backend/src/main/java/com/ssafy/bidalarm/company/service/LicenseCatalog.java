package com.ssafy.bidalarm.company.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.service.BlankText;
import com.ssafy.bidalarm.company.dto.License;
import java.io.IOException;
import java.io.InputStream;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** 서버가 가진 면허 목록과 이름 검색. FR-USER-03.6 */
@Component
public class LicenseCatalog {

  static final int MAX_RESULTS = 20;

  private final List<License> licenses;
  private final Map<String, License> byCode;

  // 파일이 없거나 깨지면 빈 목록으로 넘어가지 않고 앱이 켜지지 않게 예외를 던진다.
  @Autowired
  public LicenseCatalog(ObjectMapper objectMapper) {
    try (InputStream in = new ClassPathResource("company/licenses.json").getInputStream()) {
      this.licenses =
          List.copyOf(objectMapper.readValue(in, new TypeReference<List<License>>() {}));
    } catch (IOException e) {
      throw new IllegalStateException("면허 목록 파일(company/licenses.json)을 읽지 못했습니다", e);
    }
    this.byCode = indexByCode(licenses);
  }

  // 작은 목록으로 규칙을 확인하는 테스트용
  LicenseCatalog(List<License> licenses) {
    this.licenses = List.copyOf(licenses);
    this.byCode = indexByCode(this.licenses);
  }

  private static Map<String, License> indexByCode(List<License> licenses) {
    Map<String, License> map = new HashMap<>();
    for (License l : licenses) {
      map.putIfAbsent(l.code(), l);
    }
    return map;
  }

  public List<License> licenses() {
    return licenses;
  }

  /** 코드가 정확히 같은 면허. 없으면 비어 있다. */
  public Optional<License> find(String code) {
    return Optional.ofNullable(byCode.get(code));
  }

  /** 공백·대소문자를 무시하고 이름에 든 면허. 시작하는 것 먼저, 이름순, 코드순, 20개까지. */
  public List<License> search(String keyword) {
    String key = normalize(keyword);
    if (key.isEmpty()) {
      return List.of();
    }
    return licenses.stream()
        .filter(l -> normalize(l.name()).contains(key))
        .sorted(
            Comparator.comparing((License l) -> !normalize(l.name()).startsWith(key))
                .thenComparing(License::name)
                .thenComparing(License::code))
        .limit(MAX_RESULTS)
        .toList();
  }

  private static String normalize(String s) {
    if (s == null) {
      return "";
    }
    StringBuilder sb = new StringBuilder(s.length());
    for (int i = 0; i < s.length(); i++) {
      if (!BlankText.isBlank(s.charAt(i))) {
        sb.append(s.charAt(i));
      }
    }
    return sb.toString().toLowerCase(Locale.ROOT);
  }
}
