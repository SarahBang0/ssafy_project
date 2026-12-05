package com.ssafy.bidalarm.member.dto;

import java.time.LocalDate;

/** 탈퇴 응답과 탈퇴 창의 날짜 조회 응답. 다시 가입할 수 있는 날. FR-USER-09.1·09.2 */
public record WithdrawResponse(LocalDate rejoinableOn) {}
