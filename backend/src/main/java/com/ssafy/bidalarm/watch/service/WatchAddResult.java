package com.ssafy.bidalarm.watch.service;

import com.ssafy.bidalarm.watch.dto.WatchAddResponse;

/** 찜 결과. created가 true면 새로 만든 것(201), false면 이미 있던 것(200). FR-WATCH-01.1 */
public record WatchAddResult(WatchAddResponse response, boolean created) {}
