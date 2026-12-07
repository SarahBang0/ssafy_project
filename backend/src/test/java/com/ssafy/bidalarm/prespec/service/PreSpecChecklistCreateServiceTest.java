package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.ai.dto.AiQuestionCreated;
import com.ssafy.bidalarm.ai.dto.AiQuestionInsert;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistCreateResult;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistRow;
import com.ssafy.bidalarm.prespec.mapper.PreSpecChecklistMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** FR-PRESPEC-02.4 체크리스트 만들기 서비스 (가짜 매퍼·finder, 고정 시계 KST 2026-12-07 10:00:00). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PreSpecChecklistCreateServiceTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String NO = "R26BD00310745";
  private static final String FIXED_QUESTION = "이 사업 제안 준비에 필요한 제출 서류, 투입 인력, 수행 실적을 체크리스트로 정리해 줘.";
  private static final AuthMember MEMBER = new AuthMember(1, 10, "OWNER");
  private static final String RESULT_JSON =
      "{\"sections\":[{\"name\":\"제출 서류\",\"items\":[\"사업자등록증\"]},"
          + "{\"name\":\"투입 인력\",\"items\":[]},"
          + "{\"name\":\"수행 실적\",\"items\":[]}],\"citations\":[],\"notice\":null}";

  @Mock PreSpecFinder finder;
  @Mock PreSpecChecklistMapper mapper;
  @Mock AiQuestionMapper aiQuestionMapper;

  PreSpecChecklistService service;

  @BeforeEach
  void setUp() {
    // 밀리초가 있는 시각으로 "초" 단위 자르기도 함께 본다
    Clock clock = Clock.fixed(Instant.parse("2026-12-07T01:00:00.789Z"), KST);
    service =
        new PreSpecChecklistService(finder, mapper, new ObjectMapper(), aiQuestionMapper, clock);
    given(aiQuestionMapper.lockActiveMember(1L)).willReturn(Optional.of(1L));
    given(aiQuestionMapper.findInProgressId(1L)).willReturn(Optional.empty());
    given(mapper.findByNo(NO)).willReturn(Optional.empty());
    CleanedPreSpec found = org.mockito.Mockito.mock(CleanedPreSpec.class);
    given(found.preSpecNo()).willReturn(NO);
    given(finder.find(NO)).willReturn(found);
    given(finder.find(" r26bd00310745 ")).willReturn(found);
    // 실제 DB처럼 INSERT 뒤 질문 번호를 채운다 (Red 이후 추가, 지은 12/07)
    org.mockito.Mockito.doAnswer(
            inv -> {
              ((AiQuestionInsert) inv.getArgument(0)).setId(1L);
              return null;
            })
        .when(aiQuestionMapper)
        .insert(any());
  }

  private BusinessException expectError(AuthMember member, String no) {
    BusinessException e =
        catchThrowableOfType(BusinessException.class, () -> service.create(member, no));
    assertThat(e).isNotNull();
    return e;
  }

  private AiQuestionInsert capturedInsert() {
    ArgumentCaptor<AiQuestionInsert> captor = ArgumentCaptor.forClass(AiQuestionInsert.class);
    verify(aiQuestionMapper).insert(captor.capture());
    return captor.getValue();
  }

  // 케이스 1
  @Test
  void 저장본도_진행_중_질문도_없으면_202_접수와_CHECKLIST_행을_만든다() {
    org.mockito.Mockito.doAnswer(
            inv -> {
              ((AiQuestionInsert) inv.getArgument(0)).setId(77L);
              return null;
            })
        .when(aiQuestionMapper)
        .insert(any());

    PreSpecChecklistCreateResult result = service.create(MEMBER, NO);

    assertThat(result.saved()).isNull();
    assertThat(result.accepted()).isEqualTo(new AiQuestionCreated(77L, "PENDING"));
  }

  // 케이스 1
  @Test
  void 새_행은_task_CHECKLIST_PRE_SPEC_정리한_번호_고정_문구_고정_시계_KST_초로_저장한다() {
    service.create(MEMBER, NO);

    AiQuestionInsert insert = capturedInsert();
    assertThat(insert.getMemberId()).isEqualTo(1L);
    assertThat(insert.getTask()).isEqualTo("CHECKLIST");
    assertThat(insert.getTargetType()).isEqualTo("PRE_SPEC");
    assertThat(insert.getTargetNo()).isEqualTo(NO);
    assertThat(insert.getQuestion()).isEqualTo(FIXED_QUESTION);
    assertThat(insert.getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 12, 7, 10, 0, 0));
  }

  // 케이스 2
  @Test
  void 공백과_소문자가_섞인_번호도_정리한_DB_번호를_target_no에_저장한다() {
    service.create(MEMBER, " r26bd00310745 ");

    assertThat(capturedInsert().getTargetNo()).isEqualTo(NO);
  }

  // 케이스 3
  @Test
  void 저장본이_있으면_진행_중_질문이_있어도_200용_저장본을_돌려주고_새_행이_없다() {
    given(mapper.findByNo(NO))
        .willReturn(
            Optional.of(
                new PreSpecChecklistRow(NO, RESULT_JSON, LocalDateTime.of(2026, 12, 7, 9, 0, 0))));
    given(aiQuestionMapper.findInProgressId(1L)).willReturn(Optional.of(5L));

    PreSpecChecklistCreateResult result = service.create(MEMBER, NO);

    assertThat(result.accepted()).isNull();
    assertThat(result.saved().preSpecNo()).isEqualTo(NO);
    assertThat(result.saved().checklist().sections().get(0).items()).containsExactly("사업자등록증");
    assertThat(result.saved().checklist().madeAt())
        .isEqualTo(LocalDateTime.of(2026, 12, 7, 9, 0, 0));
    verify(aiQuestionMapper, never()).insert(any());
  }

  // 케이스 4
  @Test
  void 저장본이_없고_진행_중_질문이_있으면_429_AI_QUESTION_IN_PROGRESS와_questionId를_준다() {
    given(aiQuestionMapper.findInProgressId(1L)).willReturn(Optional.of(5L));

    BusinessException e = expectError(MEMBER, NO);

    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.AI_QUESTION_IN_PROGRESS);
    assertThat(e.getDetails()).isEqualTo(Map.of("questionId", 5L));
    verify(aiQuestionMapper, never()).insert(any());
  }

  // 케이스 5
  @Test
  void 탈퇴_회원은_번호가_잘못돼도_400보다_먼저_401이고_새_행이_없다() {
    given(aiQuestionMapper.lockActiveMember(4L)).willReturn(Optional.empty());
    given(finder.find("   ")).willThrow(new BusinessException(ErrorCode.INVALID_INPUT));

    BusinessException e = expectError(new AuthMember(4, 10, "OWNER"), "   ");

    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
    verifyNoInteractions(finder);
    verify(aiQuestionMapper, never()).insert(any());
  }

  // 케이스 6
  @ParameterizedTest
  @ValueSource(strings = {"   ", "123456789012345678901"})
  void 번호가_공백뿐이거나_21자면_400_INVALID_INPUT이고_새_행이_없다(String no) {
    given(finder.find(no)).willThrow(new BusinessException(ErrorCode.INVALID_INPUT));

    BusinessException e = expectError(MEMBER, no);

    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
    verify(aiQuestionMapper, never()).insert(any());
  }

  // 케이스 7
  @Test
  void 없는_사전규격이면_404_PRE_SPEC_NOT_FOUND이고_새_행이_없다() {
    given(finder.find("R26BD00000000"))
        .willThrow(new BusinessException(ErrorCode.PRE_SPEC_NOT_FOUND));

    BusinessException e = expectError(MEMBER, "R26BD00000000");

    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PRE_SPEC_NOT_FOUND);
    verify(aiQuestionMapper, never()).insert(any());
  }
}
