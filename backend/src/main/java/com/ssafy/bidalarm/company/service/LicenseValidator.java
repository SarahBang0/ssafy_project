package com.ssafy.bidalarm.company.service;

import com.ssafy.bidalarm.company.dto.License;
import java.util.List;
import org.springframework.stereotype.Component;

/** 보유 면허 정리·검사. FR-USER-03.7 */
@Component
public class LicenseValidator {

  private final LicenseCatalog licenseCatalog;

  public LicenseValidator(LicenseCatalog licenseCatalog) {
    this.licenseCatalog = licenseCatalog;
  }

  public List<License> validate(List<License> licenses) {
    return null;
  }
}
