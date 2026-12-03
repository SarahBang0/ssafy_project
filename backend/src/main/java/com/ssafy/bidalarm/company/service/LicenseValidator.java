package com.ssafy.bidalarm.company.service;

import com.ssafy.bidalarm.company.dto.License;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** 보유 면허 정리·검사. FR-USER-03.7 */
@Component
public class LicenseValidator {

  static final int MAX_LICENSES = 20;

  private static final String LIST_MSG = "면허는 목록에서 골라 주세요";
  private static final String MAX_MSG = "보유 면허는 " + MAX_LICENSES + "개까지 넣을 수 있어요";

  private final LicenseCatalog licenseCatalog;

  public LicenseValidator(LicenseCatalog licenseCatalog) {
    this.licenseCatalog = licenseCatalog;
  }

  public List<License> validate(List<License> licenses) {
    if (licenses == null) {
      return List.of();
    }
    Map<String, License> picked = new LinkedHashMap<>();
    for (License input : licenses) {
      if (input == null) {
        continue;
      }
      String code = input.code() == null ? null : input.code().strip();
      License found =
          licenseCatalog
              .find(code)
              .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT, LIST_MSG));
      picked.putIfAbsent(found.code(), found);
    }
    if (picked.size() > MAX_LICENSES) {
      throw new BusinessException(ErrorCode.INVALID_INPUT, MAX_MSG);
    }
    return List.copyOf(picked.values());
  }
}
