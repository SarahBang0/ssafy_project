package com.ssafy.bidalarm.company.service;

import com.ssafy.bidalarm.bid.service.BlankText;
import com.ssafy.bidalarm.company.dto.CleanKeywords;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 회사 조건의 키워드·분류 문자열을 정리하고 검사한다. */
public final class ConditionTextCleaner {

  private static final int KEYWORD_MAX_LENGTH = 50;
  private static final int CATEGORY_MAX_LENGTH = 100;
  private static final int MAX_COUNT = 20;

  private static final String INCLUDE_LENGTH_MESSAGE = "관심 키워드는 한 개에 50자까지 넣을 수 있어요";
  private static final String INCLUDE_COUNT_MESSAGE = "관심 키워드는 20개까지 넣을 수 있어요";
  private static final String EXCLUDE_LENGTH_MESSAGE = "제외 키워드는 한 개에 50자까지 넣을 수 있어요";
  private static final String EXCLUDE_COUNT_MESSAGE = "제외 키워드는 20개까지 넣을 수 있어요";
  private static final String CATEGORY_LENGTH_MESSAGE = "관심 분류는 한 개에 100자까지 넣을 수 있어요";
  private static final String CATEGORY_COUNT_MESSAGE = "관심 분류는 20개까지 넣을 수 있어요";
  private static final String OVERLAP_MESSAGE = "같은 키워드를 관심과 제외에 둘 다 넣을 수 없어요";

  private ConditionTextCleaner() {}

  public static CleanKeywords cleanKeywords(List<String> include, List<String> exclude) {
    List<String> inc =
        cleanList(include, KEYWORD_MAX_LENGTH, INCLUDE_LENGTH_MESSAGE, INCLUDE_COUNT_MESSAGE);
    List<String> exc =
        cleanList(exclude, KEYWORD_MAX_LENGTH, EXCLUDE_LENGTH_MESSAGE, EXCLUDE_COUNT_MESSAGE);
    Set<String> incKeys = new HashSet<>();
    for (String s : inc) {
      incKeys.add(key(s));
    }
    for (String s : exc) {
      if (incKeys.contains(key(s))) {
        throw invalid(OVERLAP_MESSAGE);
      }
    }
    return new CleanKeywords(inc, exc);
  }

  public static List<String> cleanCategories(List<String> categories) {
    return cleanList(
        categories, CATEGORY_MAX_LENGTH, CATEGORY_LENGTH_MESSAGE, CATEGORY_COUNT_MESSAGE);
  }

  private static List<String> cleanList(
      List<String> input, int maxLength, String lengthMessage, String countMessage) {
    List<String> result = new ArrayList<>();
    if (input == null) {
      return result;
    }
    Set<String> seen = new HashSet<>();
    for (String raw : input) {
      String s = normalize(raw);
      if (s == null) {
        continue;
      }
      if (s.codePointCount(0, s.length()) > maxLength) {
        throw invalid(lengthMessage);
      }
      if (seen.add(key(s))) {
        result.add(s);
      }
    }
    if (result.size() > MAX_COUNT) {
      throw invalid(countMessage);
    }
    return result;
  }

  /** 앞뒤 공백을 지우고 안쪽 연속 공백을 일반 공백 한 칸으로 합친다. 비면 null. */
  private static String normalize(String raw) {
    String trimmed = BlankText.trim(raw);
    if (trimmed == null) {
      return null;
    }
    StringBuilder sb = new StringBuilder();
    boolean prevBlank = false;
    for (int i = 0; i < trimmed.length(); i++) {
      char c = trimmed.charAt(i);
      if (BlankText.isBlank(c)) {
        if (!prevBlank) {
          sb.append(' ');
        }
        prevBlank = true;
      } else {
        sb.append(c);
        prevBlank = false;
      }
    }
    return sb.toString();
  }

  /** 대소문자를 무시하고 비교하기 위한 키. */
  private static String key(String s) {
    return s.toLowerCase(Locale.ROOT);
  }

  private static BusinessException invalid(String message) {
    return new BusinessException(ErrorCode.INVALID_INPUT, message);
  }
}
