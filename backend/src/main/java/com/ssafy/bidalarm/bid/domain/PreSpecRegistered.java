package com.ssafy.bidalarm.bid.domain;

import java.time.LocalDateTime;

/** 사전규격 한 건의 번호와 등록일시(null 가능). FR-DATA-10.1 */
public record PreSpecRegistered(String preSpecNo, LocalDateTime registeredAt) {}
