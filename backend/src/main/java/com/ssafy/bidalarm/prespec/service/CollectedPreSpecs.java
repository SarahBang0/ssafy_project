package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.global.client.G2bPreSpec;
import java.util.List;

/** 한 구간을 끝 페이지까지 받은 사전규격 결과. */
public record CollectedPreSpecs(List<G2bPreSpec> items, int callCount) {}
