package com.ssafy.bidalarm.company.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.company.dto.License;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-USER-03.6 서버 면허 목록과 검색. Spring 없이 쓴다. 규칙은 작은 목록, 파일은 형식과 몇 개만. */
class LicenseCatalogTest {

  private static License lic(String code, String name) {
    return new License(code, name);
  }

  private static List<String> codes(List<License> found) {
    return found.stream().map(License::code).toList();
  }

  // 1
  @Test
  void 실제_목록_파일은_2915개이고_코드_이름_형식과_대표_면허가_맞다() {
    // Given 서버 목록 파일
    LicenseCatalog catalog = new LicenseCatalog(new ObjectMapper());

    // When
    List<License> licenses = catalog.licenses();

    // Then
    assertThat(licenses).hasSize(2915);
    Set<String> unique = new HashSet<>();
    for (License l : licenses) {
      unique.add(l.code());
    }
    assertThat(unique).hasSize(2915);
    assertThat(licenses).allMatch(l -> l.code().matches("[0-9]{4}"));
    assertThat(licenses)
        .allMatch(l -> !l.name().isEmpty() && l.name().equals(l.name().strip()))
        .allMatch(l -> l.name().codePointCount(0, l.name().length()) <= 200);
    assertThat(unique).doesNotContain("9998");
    assertThat(licenses)
        .contains(
            lic("0036", "정보통신공사업"),
            lic("1468", "소프트웨어사업자(컴퓨터관련서비스사업)"),
            lic("9901", "기타자유업(행사대행업)"));
  }

  // 3
  @ParameterizedTest
  @CsvSource({"정보 통신 공사,0036", "'정보　통신공사',0036", "iso,2000"})
  void 공백과_대소문자를_무시하고_찾는다(String keyword, String expectedCode) {
    // Given 값 3개인 작은 목록 (영문 이름은 대문자)
    LicenseCatalog catalog =
        new LicenseCatalog(
            List.of(
                lic("0036", "정보통신공사업"),
                lic("1468", "소프트웨어사업자(컴퓨터관련서비스사업)"),
                lic("2000", "ISO컨설팅업")));

    // When
    List<License> found = catalog.search(keyword);

    // Then
    assertThat(codes(found)).containsExactly(expectedCode);
  }

  // 4
  @Test
  void 검색어로_시작하는_이름이_먼저고_이름순_코드순이다() {
    // Given 답과 다른 순서로 넣은 목록. "가정보관리업"은 이름순으로 앞이지만 "정보"로 시작하지 않는다.
    LicenseCatalog catalog =
        new LicenseCatalog(
            List.of(
                lic("5001", "가정보관리업"),
                lic("9001", "정보통신공사업"),
                lic("3000", "정보처리업"),
                lic("0036", "정보통신공사업"),
                lic("2000", "정보보호업")));

    // When
    List<License> found = catalog.search("정보");

    // Then 시작하는 것(이름순, 같은 이름은 코드순) → 중간에 든 것
    assertThat(codes(found)).containsExactly("2000", "3000", "0036", "9001", "5001");
  }

  // 4
  @Test
  void 공백이_든_검색어로도_시작하는_이름이_먼저다() {
    // Given 같은 목록
    LicenseCatalog catalog =
        new LicenseCatalog(
            List.of(
                lic("5001", "가정보관리업"),
                lic("9001", "정보통신공사업"),
                lic("3000", "정보처리업"),
                lic("0036", "정보통신공사업"),
                lic("2000", "정보보호업")));

    // When 공백이 든 검색어
    List<License> found = catalog.search(" 정 보 ");

    // Then
    assertThat(codes(found)).containsExactly("2000", "3000", "0036", "9001", "5001");
  }

  // 5
  @Test
  void 맞는_것이_21개면_정렬한_앞_20개만_나온다() {
    // Given 21개를 이름 역순으로 넣는다 (서비스01 ~ 서비스21)
    List<License> list = new ArrayList<>();
    for (int i = 21; i >= 1; i--) {
      list.add(lic(String.valueOf(1000 + i), String.format("서비스%02d", i)));
    }
    LicenseCatalog catalog = new LicenseCatalog(list);

    // When
    List<License> found = catalog.search("서비스");

    // Then 서비스01 ~ 서비스20, 서비스21은 빠진다
    assertThat(found).hasSize(20);
    assertThat(found.get(0).name()).isEqualTo("서비스01");
    assertThat(found.get(19).name()).isEqualTo("서비스20");
    assertThat(found).extracting(License::name).doesNotContain("서비스21");
  }

  // 6
  @Test
  void 이름에_슬래시와_쉼표가_든_면허는_이름_전체가_나온다() {
    // Given
    String name = "공공하수도 관리대행업(공공하수도-10,000㎥/일 이상)";
    LicenseCatalog catalog = new LicenseCatalog(List.of(lic("0500", name), lic("0036", "정보통신공사업")));

    // When
    List<License> found = catalog.search("하수도");

    // Then
    assertThat(found).containsExactly(lic("0500", name));
  }

  // 7
  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   ", "　　", " 　 ", "없는면허"})
  void 맞는_것이_없거나_검색어가_비면_빈_목록이다(String keyword) {
    // Given 목록은 실제로 맞는 검색어로는 찾아진다
    LicenseCatalog catalog =
        new LicenseCatalog(List.of(lic("0036", "정보통신공사업"), lic("2000", "ISO컨설팅업")));
    assertThat(codes(catalog.search("정보통신"))).containsExactly("0036");

    // When
    List<License> found = catalog.search(keyword);

    // Then
    assertThat(found).isEmpty();
  }
}
