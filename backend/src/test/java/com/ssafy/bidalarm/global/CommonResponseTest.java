package com.ssafy.bidalarm.global;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.config.JacksonConfig;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest(controllers = TestApiController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class})
@ExtendWith(OutputCaptureExtension.class)
class CommonResponseTest {

  @Autowired MockMvc mockMvc;

  @Test
  void 정상이면_200과_success_true와_data가_그대로_나가고_error는_null이다() throws Exception {
    mockMvc
        .perform(get("/test/ok"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.name").value("공고"))
        .andExpect(jsonPath("$.error").value(nullValue()));
  }

  @Test
  void data가_null이어도_200이고_data와_error가_null이다() throws Exception {
    mockMvc
        .perform(get("/test/ok-null"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data").value(nullValue()))
        .andExpect(jsonPath("$.error").value(nullValue()));
  }

  @Test
  void BusinessException은_그_상태와_코드와_기본문구로_변환된다() throws Exception {
    mockMvc
        .perform(get("/test/business"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.data").value(nullValue()))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value(ErrorCode.INVALID_INPUT.getDefaultMessage()));
  }

  @Test
  void BusinessException에_직접_문구를_주면_그_문구가_나간다() throws Exception {
    mockMvc
        .perform(get("/test/business-message"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value("직접 문구"));
  }

  @Test
  void 알_수_없는_예외는_500과_일반문구이고_내부메시지는_응답에_없고_ERROR로그가_남는다(CapturedOutput output) throws Exception {
    MvcResult result =
        mockMvc
            .perform(get("/test/unknown"))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"))
            .andExpect(
                jsonPath("$.error.message").value(ErrorCode.INTERNAL_ERROR.getDefaultMessage()))
            .andReturn();

    assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
        .doesNotContain("내부 비밀");
    assertThat(output.getAll()).contains("처리되지 않은 예외");
  }

  @Test
  void 본문_검증에_실패하면_400_INVALID_INPUT이다() throws Exception {
    mockMvc
        .perform(
            post("/test/valid").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  @Test
  void 파라미터_타입이_맞지_않으면_400_INVALID_INPUT이다() throws Exception {
    mockMvc
        .perform(get("/test/type").param("id", "abc"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  @Test
  void 필수_파라미터가_없으면_400_INVALID_INPUT이다() throws Exception {
    mockMvc
        .perform(get("/test/required"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  @Test
  void 깨진_JSON_본문이면_400_INVALID_INPUT이다() throws Exception {
    mockMvc
        .perform(post("/test/valid").contentType(MediaType.APPLICATION_JSON).content("{깨진"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  @Test
  void LocalDateTime은_KST_오프셋이_붙은_ISO로_나가고_null_날짜는_null이다() throws Exception {
    mockMvc
        .perform(get("/test/date"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.at").value("2026-11-30T14:00:00+09:00"))
        .andExpect(jsonPath("$.data.none").value(nullValue()));
  }

  @Test
  void 컨트롤러_파라미터_제약을_어기면_400_INVALID_INPUT이다() throws Exception {
    mockMvc
        .perform(get("/test/page").param("page", "0"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  @Test
  void 필수_요청_헤더가_없으면_400_INVALID_INPUT이다() throws Exception {
    mockMvc
        .perform(get("/test/header"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }
}
