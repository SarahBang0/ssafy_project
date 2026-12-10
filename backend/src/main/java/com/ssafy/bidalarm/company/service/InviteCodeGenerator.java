package com.ssafy.bidalarm.company.service;

import java.security.SecureRandom;
import java.util.random.RandomGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** 초대 코드 생성기 (빈 껍데기). FR-USER-07.2 */
@Component
public class InviteCodeGenerator {

  private final RandomGenerator random;

  @Autowired
  public InviteCodeGenerator() {
    this(new SecureRandom());
  }

  public InviteCodeGenerator(RandomGenerator random) {
    this.random = random;
  }

  public String next() {
    throw new UnsupportedOperationException("FR-USER-07.2 미구현");
  }
}
