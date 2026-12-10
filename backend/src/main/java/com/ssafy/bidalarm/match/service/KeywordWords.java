package com.ssafy.bidalarm.match.service;

import java.util.ArrayList;
import java.util.List;

/** 키워드를 공백으로 나눈 단어 목록으로 바꾼다. 공고·사전규격 맞춤 조회가 같이 쓴다. */
final class KeywordWords {

  private KeywordWords() {}

  static List<List<String>> toKeywordWords(List<String> keywords) {
    List<List<String>> result = new ArrayList<>();
    if (keywords == null) {
      return result;
    }
    for (String keyword : keywords) {
      List<String> words = new ArrayList<>();
      for (String word : keyword.split(" ")) {
        if (!word.isEmpty()) {
          words.add(escapeLike(word));
        }
      }
      if (!words.isEmpty()) {
        result.add(words);
      }
    }
    return result;
  }

  /** toKeywordWords와 같은 규칙(공백뿐인 키워드 제외)으로 거른 키워드 원문 목록. matchFlags와 짝짓는다. */
  static List<String> toKeywordTexts(List<String> keywords) {
    List<String> result = new ArrayList<>();
    if (keywords == null) {
      return result;
    }
    for (String keyword : keywords) {
      if (hasWord(keyword)) {
        result.add(keyword);
      }
    }
    return result;
  }

  private static boolean hasWord(String keyword) {
    for (String word : keyword.split(" ")) {
      if (!word.isEmpty()) {
        return true;
      }
    }
    return false;
  }

  private static String escapeLike(String s) {
    return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
  }
}
