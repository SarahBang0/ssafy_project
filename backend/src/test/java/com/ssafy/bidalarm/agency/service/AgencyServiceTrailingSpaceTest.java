package com.ssafy.bidalarm.agency.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.agency.dto.AgencyDetail;
import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * FR-REVIEW-01.2 #757 리뷰: MySQL의 utf8mb4_bin은 PAD SPACE라 'ABC ' = 'ABC'가 참이다. H2는 구분해 못 잡으니 매퍼를 목으로
 * 두고 MySQL처럼 뒤 공백을 무시하고 행을 돌려준다고 흉내 낸다.
 */
@SpringBootTest
class AgencyServiceTrailingSpaceTest {

  @Autowired AgencyService service;
  @MockitoBean AgencyMapper mapper;

  @BeforeEach
  void setUp() {
    AgencyDetail row = mock(AgencyDetail.class);
    when(row.agencyCode()).thenReturn("ABC");
    when(row.agencyName()).thenReturn("가기관");
    when(mapper.findByCode(anyString())).thenReturn(Optional.of(row));
  }

  @Test
  void DB가_뒤_공백을_무시하고_행을_돌려줘도_받은_코드와_다르면_404다() {
    // When
    BusinessException e =
        catchThrowableOfType(BusinessException.class, () -> service.getDetail("ABC "));

    // Then
    assertThat(e).isNotNull();
    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.AGENCY_NOT_FOUND);
  }

  @Test
  void 받은_코드와_같은_행이면_그대로_돌려준다() {
    // When / Then
    assertThat(service.getDetail("ABC").agencyCode()).isEqualTo("ABC");
  }
}
