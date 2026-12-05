package com.ssafy.bidalarm.agency.service;

/** 리뷰 글을 목록용 한 줄로 줄인다. FR-REVIEW-06.1 */
public final class ReviewSummaryLine {

  private static final int MAX = 60;

  private ReviewSummaryLine() {}

  public static String of(String content) {
    String line = content.replaceAll("[ \\r\\n\\t]+", " ").replaceAll("^ | $", "");
    if (line.codePointCount(0, line.length()) <= MAX) {
      return line;
    }
    String head = line.substring(0, line.offsetByCodePoints(0, MAX));
    return head.replaceAll(" +$", "") + "…";
  }
}
