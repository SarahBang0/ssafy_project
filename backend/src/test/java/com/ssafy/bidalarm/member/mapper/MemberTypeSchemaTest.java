package com.ssafy.bidalarm.member.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-USER-07.1 company.invite_code · member.member_type 칸 (H2). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class MemberTypeSchemaTest {

  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    // 테스트 트랜잭션 안에서 넣으므로 끝나면 롤백된다.
    jdbc = new JdbcTemplate(dataSource);
  }

  private long insertCompany(String name, String inviteCode) {
    jdbc.update("INSERT INTO company (name, invite_code) VALUES (?, ?)", name, inviteCode);
    return jdbc.queryForObject("SELECT MAX(id) FROM company", Long.class);
  }

  private long insertCompanyPlain() {
    jdbc.update("INSERT INTO company (name) VALUES ('회사')");
    return jdbc.queryForObject("SELECT MAX(id) FROM company", Long.class);
  }

  // 1
  @Test
  void 두_회사에_같은_초대코드를_넣으면_무결성_위반이다() {
    // Given 초대코드 ABCD2345를 가진 회사
    insertCompany("회사1", "ABCD2345");

    // When / Then
    assertThatThrownBy(() -> insertCompany("회사2", "ABCD2345"))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  // 2
  @Test
  void 두_회사의_초대코드가_모두_NULL이어도_저장된다() {
    // When / Then
    assertThatCode(
            () -> {
              insertCompany("회사1", null);
              insertCompany("회사2", null);
            })
        .doesNotThrowAnyException();
    Integer count =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM company WHERE invite_code IS NULL AND name IN ('회사1', '회사2')",
            Integer.class);
    assertThat(count).isEqualTo(2);
  }

  // 3
  @Test
  void member_type이_허용값이_아니면_CHECK_위반이다() {
    // Given
    long companyId = insertCompanyPlain();

    // When / Then
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO member (company_id, email, name, role, status, member_type)"
                        + " VALUES (?, ?, '회원', 'MEMBER', 'ACTIVE', 'FOO')",
                    companyId,
                    UUID.randomUUID() + "@test.com"))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  // 4
  @Test
  void member_type을_안_주고_넣은_회원은_COMPANY다() {
    // Given
    long companyId = insertCompanyPlain();
    String email = UUID.randomUUID() + "@test.com";

    // When
    jdbc.update(
        "INSERT INTO member (company_id, email, name, role, status)"
            + " VALUES (?, ?, '회원', 'MEMBER', 'ACTIVE')",
        companyId,
        email);

    // Then
    String type =
        jdbc.queryForObject("SELECT member_type FROM member WHERE email = ?", String.class, email);
    assertThat(type).isEqualTo("COMPANY");
  }
}
