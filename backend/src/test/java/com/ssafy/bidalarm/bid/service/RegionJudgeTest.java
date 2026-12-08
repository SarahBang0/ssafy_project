package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.QualificationReason;
import com.ssafy.bidalarm.bid.domain.QualificationStatus;
import com.ssafy.bidalarm.bid.domain.RegionJudgement;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class RegionJudgeTest {

  private final RegionJudge judge = new RegionJudge();

  private static void assertMet(RegionJudgement r) {
    assertThat(r.status()).isEqualTo(QualificationStatus.MET);
    assertThat(r.reasons()).isEmpty();
  }

  private static void assertOnlyReason(
      RegionJudgement r,
      QualificationStatus status,
      String code,
      List<String> limits,
      String companyRegion) {
    assertThat(r.status()).isEqualTo(status);
    assertThat(r.reasons()).hasSize(1);
    QualificationReason reason = r.reasons().get(0);
    assertThat(reason.code()).isEqualTo(code);
    assertThat(reason.groupNo()).isNull();
    assertThat(reason.required()).isNull();
    assertThat(reason.missing()).isNull();
    assertThat(reason.limits()).isEqualTo(limits);
    assertThat(reason.companyRegion()).isEqualTo(companyRegion);
  }

  @ParameterizedTest
  @ValueSource(strings = {"부산광역시", "부산광역시 해운대구"})
  void 제한이_시도이면_같은_시도의_회사는_충족이다(String company) {
    RegionJudgement r = judge.judge(List.of("부산광역시"), company);

    assertMet(r);
  }

  @Test
  void 제한이_시군구이고_회사가_같은_시군구이면_충족이다() {
    RegionJudgement r = judge.judge(List.of("경상남도 밀양시"), "경상남도 밀양시");

    assertMet(r);
  }

  @Test
  void 제한이_시군구이고_회사가_시도만이면_확인필요이다() {
    RegionJudgement r = judge.judge(List.of("경상남도 밀양시"), "경상남도");

    assertOnlyReason(
        r, QualificationStatus.UNKNOWN, "REGION_DETAIL_UNKNOWN", List.of("경상남도 밀양시"), "경상남도");
  }

  @Test
  void 제한이_시군구이고_회사가_다른_시군구이면_미충족이다() {
    RegionJudgement r = judge.judge(List.of("경상남도 밀양시"), "경상남도 창원시");

    assertOnlyReason(
        r, QualificationStatus.NOT_MET, "REGION_MISMATCH", List.of("경상남도 밀양시"), "경상남도 창원시");
  }

  @Test
  void 제한이_여러_개이면_하나라도_맞을_때_충족이다() {
    RegionJudgement r = judge.judge(List.of("서울특별시", "경기도"), "경기도 수원시");

    assertMet(r);
  }

  @ParameterizedTest
  @ValueSource(strings = {"강원특별자치도 삼척시", "강원특별자치도"})
  void 제한이_읍면동이고_회사_층이_모자라면_확인필요이다(String company) {
    List<String> limits = List.of("강원특별자치도 삼척시 도계읍 고사리");

    RegionJudgement r = judge.judge(limits, company);

    assertOnlyReason(r, QualificationStatus.UNKNOWN, "REGION_DETAIL_UNKNOWN", limits, company);
  }

  @ParameterizedTest
  @ValueSource(strings = {"강원특별자치도 강릉시", "경기도 수원시"})
  void 제한이_읍면동이고_회사의_윗층이_다르면_미충족이다(String company) {
    List<String> limits = List.of("강원특별자치도 삼척시 도계읍 고사리");

    RegionJudgement r = judge.judge(limits, company);

    assertOnlyReason(r, QualificationStatus.NOT_MET, "REGION_MISMATCH", limits, company);
  }

  @Test
  void 시도가_다르면_시군구_제한은_미충족이다() {
    RegionJudgement r = judge.judge(List.of("경상남도 밀양시"), "부산광역시");

    assertOnlyReason(
        r, QualificationStatus.NOT_MET, "REGION_MISMATCH", List.of("경상남도 밀양시"), "부산광역시");
  }

  @Test
  void 시도가_다르면_시도_제한은_미충족이다() {
    RegionJudgement r = judge.judge(List.of("부산광역시"), "서울특별시 강남구");

    assertOnlyReason(
        r, QualificationStatus.NOT_MET, "REGION_MISMATCH", List.of("부산광역시"), "서울특별시 강남구");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"  "})
  void 회사_지역이_비어_있고_제한이_있으면_확인필요이다(String company) {
    RegionJudgement r = judge.judge(List.of("부산광역시"), company);

    assertOnlyReason(r, QualificationStatus.UNKNOWN, "COMPANY_REGION_EMPTY", null, null);
  }

  @Test
  void 제한_이름이_NULL인_행이_있어도_다른_행이_충족이면_충족이다() {
    RegionJudgement r = judge.judge(Arrays.asList(null, "부산광역시"), "부산광역시");

    assertMet(r);
    assertThat(r.limits()).containsExactly("부산광역시");
  }

  @Test
  void 제한_이름이_NULL_하나뿐이면_확인필요이다() {
    RegionJudgement r = judge.judge(Arrays.asList((String) null), "부산광역시");

    assertOnlyReason(r, QualificationStatus.UNKNOWN, "REGION_NAME_EMPTY", null, null);
    assertThat(r.limits()).isEmpty();
  }

  @Test
  void 제한_이름이_빈_문자열_하나뿐이면_NULL과_같이_확인필요이다() {
    RegionJudgement r = judge.judge(List.of(""), "부산광역시");

    assertOnlyReason(r, QualificationStatus.UNKNOWN, "REGION_NAME_EMPTY", null, null);
    assertThat(r.limits()).isEmpty();
  }

  @Test
  void 확인필요_행과_미충족_행이_섞이면_확인필요이고_이유는_확인필요만_담는다() {
    RegionJudgement r = judge.judge(List.of("경상남도 밀양시", "부산광역시"), "경상남도");

    assertThat(r.status()).isEqualTo(QualificationStatus.UNKNOWN);
    assertThat(r.reasons())
        .extracting(QualificationReason::code)
        .containsExactly("REGION_DETAIL_UNKNOWN");
    assertThat(r.reasons().get(0).companyRegion()).isEqualTo("경상남도");
  }

  @Test
  void 제한_이름의_앞뒤_공백과_여러_공백은_무시하고_비교하며_결과_제한은_원래_이름이다() {
    RegionJudgement r = judge.judge(List.of("  부산광역시   해운대구 "), "부산광역시 해운대구");

    assertMet(r);
    assertThat(r.limits()).containsExactly("  부산광역시   해운대구 ");
  }

  @Test
  void 별칭은_다른_글자라서_미충족이다() {
    RegionJudgement r = judge.judge(List.of("  부산광역시   해운대구 "), "경남");

    assertThat(r.status()).isEqualTo(QualificationStatus.NOT_MET);
    assertThat(r.reasons())
        .extracting(QualificationReason::code)
        .containsExactly("REGION_MISMATCH");
  }

  @Test
  void 제한_목록이_비면_회사_지역이_없어도_충족이다() {
    RegionJudgement r = judge.judge(List.of(), null);

    assertMet(r);
    assertThat(r.limits()).isEmpty();
  }
}
