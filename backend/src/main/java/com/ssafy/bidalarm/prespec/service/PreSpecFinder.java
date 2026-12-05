package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.mapper.PreSpecMapper;
import java.util.Locale;
import org.springframework.stereotype.Service;

/** 사전규격 상세 조회 (입력 정리·404). FR-PRESPEC-01.1 */
@Service
public class PreSpecFinder {

  private static final int MAX_PRE_SPEC_NO_LENGTH = 20;

  private final PreSpecMapper mapper;

  public PreSpecFinder(PreSpecMapper mapper) {
    this.mapper = mapper;
  }

  public CleanedPreSpec find(String preSpecNo) {
    if (preSpecNo == null) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    String cleaned = preSpecNo.strip();
    if (cleaned.isEmpty() || cleaned.length() > MAX_PRE_SPEC_NO_LENGTH) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    return mapper
        .findByNo(cleaned.toUpperCase(Locale.ROOT))
        .orElseThrow(() -> new BusinessException(ErrorCode.PRE_SPEC_NOT_FOUND));
  }
}
