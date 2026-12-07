package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.bidalarm.bid.dto.ChangedBidsResponse;
import com.ssafy.bidalarm.bid.mapper.BidChangeReadMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** FR-BID-05.4 「변경됨」 따로 묻기 서비스. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BidChangedServiceTest {

  @Mock BidChangeReadMapper readMapper;

  @InjectMocks BidChangedService service;

  // 케이스 2
  @Test
  void 공백_소문자_중복을_정리해_매퍼로_한_번_묻고_요청_순서로_돌려준다() {
    given(readMapper.findChangedBidNos(List.of("R26BK0001", "R26BK0002")))
        .willReturn(List.of("R26BK0002", "R26BK0001"));

    ChangedBidsResponse response = service.find(" r26bk0001 , R26BK0002,,R26BK0001");

    verify(readMapper, times(1)).findChangedBidNos(List.of("R26BK0001", "R26BK0002"));
    assertThat(response.changedBidNos()).containsExactly("R26BK0001", "R26BK0002");
  }

  // 케이스 3
  @Test
  void 입력이_null이면_매퍼를_부르지_않고_빈_배열이다() {
    assertThat(service.find(null).changedBidNos()).isEmpty();
    verifyNoInteractions(readMapper);
  }

  // 케이스 3
  @Test
  void 입력이_빈_문자열이면_매퍼를_부르지_않고_빈_배열이다() {
    assertThat(service.find("").changedBidNos()).isEmpty();
    verifyNoInteractions(readMapper);
  }

  // 케이스 3
  @Test
  void 입력이_쉼표와_공백뿐이면_매퍼를_부르지_않고_빈_배열이다() {
    assertThat(service.find(" , ").changedBidNos()).isEmpty();
    verifyNoInteractions(readMapper);
  }

  // 케이스 4
  @Test
  void 스무_자를_넘는_조각은_버리고_정상_번호만_매퍼로_보낸다() {
    given(readMapper.findChangedBidNos(List.of("R26BK0001"))).willReturn(List.of("R26BK0001"));

    ChangedBidsResponse response = service.find("R26BK0001,ABCDEFGHIJKLMNOPQRSTU");

    verify(readMapper).findChangedBidNos(List.of("R26BK0001"));
    assertThat(response.changedBidNos()).containsExactly("R26BK0001");
  }

  // 케이스 5
  @Test
  void 서로_다른_번호가_101개면_INVALID_INPUT이다() {
    String input = numbers(101);

    assertThatThrownBy(() -> service.find(input))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.INVALID_INPUT);
    verifyNoInteractions(readMapper);
  }

  // 케이스 5
  @Test
  void 서로_다른_번호가_100개면_정상으로_매퍼를_부른다() {
    given(readMapper.findChangedBidNos(anyList())).willReturn(List.of());

    ChangedBidsResponse response = service.find(numbers(100));

    verify(readMapper).findChangedBidNos(anyList());
    assertThat(response.changedBidNos()).isEmpty();
  }

  private static String numbers(int n) {
    return IntStream.range(0, n)
        .mapToObj(i -> String.format("R26BK%08d", i))
        .collect(Collectors.joining(","));
  }
}
