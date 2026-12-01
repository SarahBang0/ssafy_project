package com.ssafy.bidalarm.bid.service;

/** 검색어 공백 기준 (전각 공백 포함). FR-BID-02.3·02.7 */
public final class BlankText {

  private BlankText() {}

  public static boolean isBlank(char c) {
    return Character.isWhitespace(c) || c == '　';
  }

  /** 앞뒤 공백을 지운다. null이거나 공백뿐이면 null. */
  public static String trim(String s) {
    if (s == null) {
      return null;
    }
    int start = 0;
    int end = s.length();
    while (start < end && isBlank(s.charAt(start))) {
      start++;
    }
    while (end > start && isBlank(s.charAt(end - 1))) {
      end--;
    }
    return start == end ? null : s.substring(start, end);
  }
}
