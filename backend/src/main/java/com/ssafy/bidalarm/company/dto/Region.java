package com.ssafy.bidalarm.company.dto;

import java.util.List;

/** 시·도와 그 아래 시·군·구. FR-USER-03.1 */
public record Region(String name, List<String> districts) {}
