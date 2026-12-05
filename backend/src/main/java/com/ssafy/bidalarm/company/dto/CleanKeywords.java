package com.ssafy.bidalarm.company.dto;

import java.util.List;

/** 정리를 마친 관심·제외 키워드. */
public record CleanKeywords(List<String> include, List<String> exclude) {}
