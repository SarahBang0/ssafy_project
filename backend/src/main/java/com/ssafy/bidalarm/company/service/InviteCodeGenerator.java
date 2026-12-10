package com.ssafy.bidalarm.company.service;

import java.security.SecureRandom;
import java.util.random.RandomGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** 초대 코드 생성기. FR-USER-07.2 */
@Component
public class InviteCodeGenerator {

  private static final String CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  private static final int LENGTH = 8;

  private final RandomGenerator random;

  @Autowired
  public InviteCodeGenerator() {
    this(new SecureRandom());
  }

  public InviteCodeGenerator(RandomGenerator random) {
    this.random = random;
  }

  public String next() {
    StringBuilder sb = new StringBuilder(LENGTH);
    for (int i = 0; i < LENGTH; i++) {
      sb.append(CHARS.charAt(random.nextInt(CHARS.length())));
    }
    return sb.toString();
  }
}
