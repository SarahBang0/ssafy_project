package com.ssafy.bidalarm.global.parse;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;

/** 조달청 API 문자열 값을 안전하게 변환한다 (FR-DATA-04.1). 실패·빈 값은 null. */
public final class G2bValues {

  private static final Pattern DIGITS = Pattern.compile("[0-9]+");
  private static final DateTimeFormatter WITH_SECONDS =
      DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);
  private static final DateTimeFormatter WITHOUT_SECONDS =
      DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT);

  private G2bValues() {}

  public static String text(String raw) {
    if (raw == null) {
      return null;
    }
    String stripped = raw.strip();
    return stripped.isEmpty() ? null : stripped;
  }

  public static Long amount(String raw) {
    String text = text(raw);
    if (text == null || !DIGITS.matcher(text).matches()) {
      return null;
    }
    try {
      return Long.parseLong(text);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  public static LocalDateTime dateTime(String raw) {
    String text = text(raw);
    if (text == null) {
      return null;
    }
    for (DateTimeFormatter formatter : new DateTimeFormatter[] {WITH_SECONDS, WITHOUT_SECONDS}) {
      try {
        return LocalDateTime.parse(text, formatter);
      } catch (RuntimeException e) {
        // 다음 형식 시도
      }
    }
    return null;
  }
}
