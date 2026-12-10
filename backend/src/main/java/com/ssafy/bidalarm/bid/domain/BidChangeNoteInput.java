package com.ssafy.bidalarm.bid.domain;

import java.util.List;

/** 변경 해설 AI 입력: 코드가 만든 사실 문장들과 추가된 첨부 이름. FR-AI-06.2 */
public record BidChangeNoteInput(List<String> facts, List<String> addedFiles) {}
