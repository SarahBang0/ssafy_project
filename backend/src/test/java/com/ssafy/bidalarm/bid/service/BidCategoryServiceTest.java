package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.ssafy.bidalarm.bid.domain.BidCategoryCount;
import com.ssafy.bidalarm.bid.dto.BidCategoryFilterRequest;
import com.ssafy.bidalarm.bid.dto.BidCategoryGroup;
import com.ssafy.bidalarm.bid.dto.BidCategoryItem;
import com.ssafy.bidalarm.bid.dto.BidCategoryResponse;
import com.ssafy.bidalarm.bid.mapper.BidCategoryMapper;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BidCategoryServiceTest {

  private static final Clock KST_CLOCK =
      Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneId.of("Asia/Seoul"));
  private static final LocalDateTime COLLECTED = LocalDateTime.of(2026, 12, 3, 8, 0);

  BidCategoryMapper mapper;
  CollectLogMapper collectLogMapper;
  BidCategoryService service;

  @BeforeEach
  void 준비() {
    mapper = mock(BidCategoryMapper.class);
    collectLogMapper = mock(CollectLogMapper.class);
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.empty());
    service = new BidCategoryService(KST_CLOCK, mapper, collectLogMapper);
  }

  private static BidCategoryCount row(String large, String mid, long count) {
    return new BidCategoryCount(large, mid, count);
  }

  private BidCategoryResponse readWith(BidCategoryCount... rows) {
    given(mapper.countByCategory(any())).willReturn(List.of(rows));
    return service.read(BidCategoryFilterRequest.empty());
  }

  private static List<String> largeNames(BidCategoryResponse r) {
    return r.groups().stream().map(BidCategoryGroup::largeName).toList();
  }

  private static List<String> itemNames(BidCategoryGroup g) {
    return g.categories().stream().map(BidCategoryItem::name).toList();
  }

  @Test
  @DisplayName("1. 대소문자만 다른 중분류는 한 줄로 합쳐 건수를 더한다")
  void 대소문자만_다른_중분류는_합쳐진다() {
    BidCategoryResponse r = readWith(row("X", "SW 및 시스템 개발", 2), row("X", "sw 및 시스템 개발", 1));

    assertThat(r.groups()).hasSize(1);
    assertThat(r.groups().get(0).categories())
        .containsExactly(new BidCategoryItem("SW 및 시스템 개발", 3));
  }

  @Test
  @DisplayName("2. 합친 표기의 건수가 같으면 문자열 순서가 앞선 표기를 보인다")
  void 합친_표기_건수가_같으면_이름순_앞_표기() {
    BidCategoryResponse r = readWith(row("X", "sw 및 시스템 개발", 2), row("X", "SW 및 시스템 개발", 2));

    assertThat(r.groups().get(0).categories().get(0).name()).isEqualTo("SW 및 시스템 개발");
  }

  @Test
  @DisplayName("3. 같은 중분류가 여러 대분류에 있으면 건수가 가장 많은 대분류 한 곳에만 합쳐진다")
  void 같은_중분류는_건수_많은_대분류에_합쳐진다() {
    BidCategoryResponse r = readWith(row("X", "임대", 3), row("Y", "임대", 1));

    assertThat(largeNames(r)).containsExactly("X");
    assertThat(r.groups().get(0).categories()).containsExactly(new BidCategoryItem("임대", 4));
  }

  @Test
  @DisplayName("4-1. 대분류 건수가 같으면 대분류 이름이 앞선 쪽에 합쳐진다")
  void 건수_같으면_이름_앞선_대분류() {
    BidCategoryResponse r = readWith(row("X", "임대", 2), row("Y", "임대", 2));

    assertThat(largeNames(r)).containsExactly("X");
    assertThat(r.groups().get(0).categories()).containsExactly(new BidCategoryItem("임대", 4));
  }

  @Test
  @DisplayName("4-2. 건수가 모두 0이어도 이름이 앞선 대분류에 0건으로 남는다")
  void 건수_0이어도_이름_앞선_대분류() {
    BidCategoryResponse r = readWith(row("X", "임대", 0), row("Y", "임대", 0));

    assertThat(largeNames(r)).containsExactly("X");
    assertThat(r.groups().get(0).categories()).containsExactly(new BidCategoryItem("임대", 0));
  }

  @Test
  @DisplayName("4-3. 대분류 없음과 대분류가 건수 동점이면 대분류 있는 쪽에 합쳐진다")
  void 동점이면_대분류_없음이_진다() {
    BidCategoryResponse r = readWith(row(null, "임대", 2), row("X", "임대", 2));

    assertThat(largeNames(r)).containsExactly("X");
    assertThat(r.groups().get(0).categories()).containsExactly(new BidCategoryItem("임대", 4));
  }

  @Test
  @DisplayName("4-4. 대분류 없음의 건수가 더 많으면 대분류 없음 묶음에 합쳐진다")
  void 대분류_없음이_더_많으면_대분류_없음_묶음() {
    BidCategoryResponse r = readWith(row(null, "임대", 3), row("X", "임대", 2));

    assertThat(r.groups()).hasSize(1);
    assertThat(r.groups().get(0).largeName()).isNull();
    assertThat(r.groups().get(0).categories()).containsExactly(new BidCategoryItem("임대", 5));
  }

  @Test
  @DisplayName("5. 묶음은 묶음 합 내림차순, 같으면 대분류 이름순, 대분류 없음은 늘 끝")
  void 묶음_정렬() {
    BidCategoryResponse r =
        readWith(row("Q", "q중", 5), row("P", "p중", 5), row(null, "n중", 20), row("R", "r중", 9));

    assertThat(largeNames(r)).containsExactly("R", "P", "Q", null);
  }

  @Test
  @DisplayName("6. 묶음 안 중분류는 건수 내림차순, 같으면 이름순")
  void 묶음_안_중분류_정렬() {
    BidCategoryResponse r = readWith(row("P", "b", 1), row("P", "c", 2), row("P", "a", 2));

    assertThat(itemNames(r.groups().get(0))).containsExactly("a", "c", "b");
  }

  @Test
  @DisplayName("7. 묶음 건수는 합쳐진 중분류 건수의 합이다")
  void 묶음_건수는_합() {
    BidCategoryResponse r =
        readWith(row("X", "임대", 3), row("Y", "임대", 1), row("X", "SW 및 시스템 개발", 2));

    BidCategoryGroup x = r.groups().get(0);
    assertThat(x.largeName()).isEqualTo("X");
    assertThat(x.count()).isEqualTo(6);
    assertThat(x.categories())
        .containsExactly(new BidCategoryItem("임대", 4), new BidCategoryItem("SW 및 시스템 개발", 2));
  }

  @Test
  @DisplayName("8-1. 기준 시각은 마지막 성공 수집 끝이다")
  void 기준_시각은_마지막_수집_끝() {
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.of(COLLECTED));

    assertThat(readWith(row("X", "임대", 1)).collectedAt()).isEqualTo(COLLECTED);
  }

  @Test
  @DisplayName("8-2. 수집 로그가 없으면 기준 시각은 null이다")
  void 수집_로그_없으면_기준_시각_null() {
    BidCategoryResponse r = readWith(row("X", "임대", 1));

    assertThat(r.groups())
        .containsExactly(new BidCategoryGroup("X", 1, List.of(new BidCategoryItem("임대", 1))));
    assertThat(r.collectedAt()).isNull();
  }

  @Test
  @DisplayName("9. 매퍼가 빈 목록이면 groups는 비고 기준 시각은 그대로 나온다")
  void 빈_목록이어도_기준_시각은_나온다() {
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.of(COLLECTED));

    BidCategoryResponse r = readWith();

    assertThat(r.groups()).isEmpty();
    assertThat(r.collectedAt()).isEqualTo(COLLECTED);
  }

  @Test
  @DisplayName("10. 시계가 UTC여도 매퍼에는 KST 현재 시각이 넘어간다")
  void 매퍼에는_KST_현재_시각() {
    Clock utc = Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneOffset.UTC);
    service = new BidCategoryService(utc, mapper, collectLogMapper);
    given(mapper.countByCategory(any())).willReturn(List.of());

    service.read(BidCategoryFilterRequest.empty());

    verify(mapper).countByCategory(LocalDateTime.of(2026, 12, 3, 10, 0));
  }
}
