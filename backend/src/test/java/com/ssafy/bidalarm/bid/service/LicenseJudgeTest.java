package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.LicenseGroup;
import com.ssafy.bidalarm.bid.domain.LicenseItem;
import com.ssafy.bidalarm.bid.domain.LicenseJudgement;
import com.ssafy.bidalarm.bid.domain.LicenseLimitRow;
import com.ssafy.bidalarm.bid.domain.QualificationReason;
import com.ssafy.bidalarm.bid.domain.QualificationStatus;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class LicenseJudgeTest {

  private final LicenseJudge judge = new LicenseJudge();

  private static LicenseLimitRow row(int groupNo, int limitNo, String code) {
    return new LicenseLimitRow(groupNo, limitNo, code, "면허" + code, null);
  }

  private static LicenseLimitRow row(
      int groupNo, int limitNo, String code, String name, String permitted) {
    return new LicenseLimitRow(groupNo, limitNo, code, name, permitted);
  }

  private static void assertMet(LicenseJudgement r) {
    assertThat(r.status()).isEqualTo(QualificationStatus.MET);
    assertThat(r.reasons()).isEmpty();
  }

  private static void assertNotMet(LicenseJudgement r) {
    assertThat(r.status()).isEqualTo(QualificationStatus.NOT_MET);
  }

  private static void assertMissingReason(
      QualificationReason reason, int groupNo, List<String> required, List<String> missing) {
    assertThat(reason.code()).isEqualTo("LICENSE_MISSING");
    assertThat(reason.groupNo()).isEqualTo(groupNo);
    assertThat(reason.required()).isEqualTo(required);
    assertThat(reason.missing()).isEqualTo(missing);
    assertThat(reason.limits()).isNull();
    assertThat(reason.companyRegion()).isNull();
  }

  private static void assertCodeEmptyReason(QualificationReason reason, int groupNo) {
    assertThat(reason.code()).isEqualTo("LICENSE_CODE_EMPTY");
    assertThat(reason.groupNo()).isEqualTo(groupNo);
    assertThat(reason.required()).isNull();
    assertThat(reason.missing()).isNull();
    assertThat(reason.limits()).isNull();
    assertThat(reason.companyRegion()).isNull();
  }

  /** 샘플 R26BK01773383 (12행, 8묶음). 화면: [1257과 6728] 또는 [1143과 6728] 또는 ... [6786]. */
  private static List<LicenseLimitRow> sampleRows() {
    String n1257 = "폐기물중간처분업(지정폐기물외 폐기물-소각전문)";
    String n6728 = "건설폐기물 수집·운반업";
    String n1143 = "폐기물종합처분업";
    String n6770 = "폐기물중간재활용업(지정폐기물외 폐기물)";
    String n6786 = "폐기물종합재활용업(지정폐기물외 폐기물)";
    String p1143 = "[폐기물종합처분업/1143]";
    String p1253 = "[건설폐기물 중간처리업/1253]";
    String p6786 = "[폐기물종합재활용업(지정폐기물외 폐기물)/6786]";
    return List.of(
        row(1, 1, "1257", n1257, p1143),
        row(1, 2, "6728", n6728, p1253),
        row(2, 3, "1143", n1143, ""),
        row(2, 4, "6728", n6728, p1253),
        row(3, 5, "6770", n6770, p6786),
        row(3, 6, "6728", n6728, p1253),
        row(4, 7, "6786", n6786, ""),
        row(4, 8, "6728", n6728, p1253),
        row(5, 9, "1257", n1257, p1143),
        row(6, 10, "1143", n1143, ""),
        row(7, 11, "6770", n6770, p6786),
        row(8, 12, "6786", n6786, ""));
  }

  @Test
  void 제한_면허를_모두_가지면_충족이다() {
    LicenseJudgement r = judge.judge(List.of(row(1, 1, "1468")), List.of("1468"));

    assertMet(r);
  }

  @Test
  void 제한_면허가_없으면_미충족이고_빠진_면허를_알려_준다() {
    LicenseJudgement r = judge.judge(List.of(row(1, 1, "1468")), List.of("1426"));

    assertNotMet(r);
    assertThat(r.reasons()).hasSize(1);
    assertMissingReason(r.reasons().get(0), 1, List.of("1468"), List.of("1468"));
  }

  @Test
  void 허용업종_코드를_가지면_그_행은_충족이다() {
    List<LicenseLimitRow> rows = List.of(row(1, 1, "5246", "식품제조업", "[식품제조·가공업/1399]"));

    LicenseJudgement r = judge.judge(rows, List.of("1399"));

    assertMet(r);
  }

  @Test
  void 한_묶음의_면허를_모두_가지면_충족이다() {
    List<LicenseLimitRow> rows =
        List.of(row(1, 1, "A"), row(1, 2, "B"), row(2, 3, "C"), row(2, 4, "D"));

    LicenseJudgement r = judge.judge(rows, List.of("A", "B"));

    assertMet(r);
  }

  @Test
  void 어느_묶음도_못_채우면_미충족이고_묶음마다_이유가_하나씩이다() {
    List<LicenseLimitRow> rows =
        List.of(row(1, 1, "A"), row(1, 2, "B"), row(2, 3, "C"), row(2, 4, "D"));

    LicenseJudgement r = judge.judge(rows, List.of("A", "C"));

    assertNotMet(r);
    assertThat(r.reasons()).hasSize(2);
    assertMissingReason(r.reasons().get(0), 1, List.of("A", "B"), List.of("B"));
    assertMissingReason(r.reasons().get(1), 2, List.of("C", "D"), List.of("D"));
  }

  @Test
  void 샘플_공고에서_6728만_가지면_미충족이다() {
    LicenseJudgement r = judge.judge(sampleRows(), List.of("6728"));

    assertNotMet(r);
  }

  @Test
  void 샘플_공고에서_1143을_가지면_6번_묶음으로_충족이다() {
    LicenseJudgement r = judge.judge(sampleRows(), List.of("1143"));

    assertMet(r);
  }

  @Test
  void 샘플_공고에서_허용업종_1253과_1257을_가지면_충족이다() {
    LicenseJudgement r = judge.judge(sampleRows(), List.of("1253", "1257"));

    assertMet(r);
  }

  @Test
  void 샘플_공고에서_6786을_가지면_8번_묶음으로_충족이다() {
    LicenseJudgement r = judge.judge(sampleRows(), List.of("6786"));

    assertMet(r);
  }

  @Test
  void 면허_코드는_앞의_0까지_글자_그대로_비교한다() {
    LicenseJudgement r = judge.judge(List.of(row(1, 1, "0036")), List.of("36"));

    assertNotMet(r);
  }

  @Test
  void 회사_보유_면허가_없고_제한이_있으면_확인필요이다() {
    LicenseJudgement r = judge.judge(List.of(row(1, 1, "1468")), List.of());

    assertThat(r.status()).isEqualTo(QualificationStatus.UNKNOWN);
    assertThat(r.reasons()).hasSize(1);
    QualificationReason reason = r.reasons().get(0);
    assertThat(reason.code()).isEqualTo("COMPANY_LICENSE_EMPTY");
    assertThat(reason.groupNo()).isNull();
    assertThat(reason.required()).isNull();
    assertThat(reason.missing()).isNull();
    assertThat(reason.limits()).isNull();
    assertThat(reason.companyRegion()).isNull();
  }

  @Test
  void 면허_제한이_없으면_회사_보유_면허가_없어도_충족이다() {
    LicenseJudgement r = judge.judge(List.of(), List.of());

    assertMet(r);
  }

  @Test
  void 코드가_없는_행도_허용업종_코드를_가지면_충족이다() {
    List<LicenseLimitRow> rows = List.of(row(1, 1, null, "이름만", "[x/1399]"));

    LicenseJudgement r = judge.judge(rows, List.of("1399"));

    assertMet(r);
  }

  @Test
  void 코드와_허용업종이_모두_없는_행만_있으면_확인필요이다() {
    List<LicenseLimitRow> rows = List.of(row(1, 1, null, "이름만", null));

    LicenseJudgement r = judge.judge(rows, List.of("1399"));

    assertThat(r.status()).isEqualTo(QualificationStatus.UNKNOWN);
    assertThat(r.reasons()).hasSize(1);
    assertCodeEmptyReason(r.reasons().get(0), 1);
  }

  @Test
  void 코드_없는_행이_있어도_다른_행에서_이미_못_채우면_미충족이다() {
    List<LicenseLimitRow> rows = List.of(row(1, 1, null, "이름만", null), row(1, 2, "1468"));

    LicenseJudgement r = judge.judge(rows, List.of("1399"));

    assertNotMet(r);
  }

  @Test
  void 코드_없는_행이_있고_나머지_행은_채웠으면_확인필요이다() {
    List<LicenseLimitRow> rows = List.of(row(1, 1, null, "이름만", null), row(1, 2, "1426"));

    LicenseJudgement r = judge.judge(rows, List.of("1426"));

    assertThat(r.status()).isEqualTo(QualificationStatus.UNKNOWN);
  }

  @Test
  void 확인필요_묶음과_미충족_묶음이_섞이면_확인필요_이유만_남긴다() {
    List<LicenseLimitRow> rows = List.of(row(1, 1, null, "이름만", null), row(2, 2, "1468"));

    LicenseJudgement r = judge.judge(rows, List.of("1426"));

    assertThat(r.status()).isEqualTo(QualificationStatus.UNKNOWN);
    assertThat(r.reasons()).hasSize(1);
    assertCodeEmptyReason(r.reasons().get(0), 1);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"식품제조·가공업/1399", "[식품제조·가공업]", "[식품제조·가공업/abc]"})
  void 허용업종이_깨졌거나_없으면_허용업종_없음으로_본다(String permitted) {
    List<LicenseLimitRow> rows = List.of(row(1, 1, "5246", "식품제조업", permitted));

    LicenseJudgement r = judge.judge(rows, List.of("1399"));

    assertNotMet(r);
  }

  @Test
  void 묶음과_행은_번호_순으로_정렬해_코드와_이름을_그대로_내려_준다() {
    List<LicenseLimitRow> rows =
        new ArrayList<>(
            List.of(
                row(2, 3, "C", "면허C", null),
                row(1, 2, "B", "면허B", null),
                row(1, 1, "A", "면허A", null)));

    LicenseJudgement r = judge.judge(rows, List.of("1468"));

    assertThat(r.groups())
        .containsExactly(
            new LicenseGroup(1, List.of(new LicenseItem("A", "면허A"), new LicenseItem("B", "면허B"))),
            new LicenseGroup(2, List.of(new LicenseItem("C", "면허C"))));
  }
}
