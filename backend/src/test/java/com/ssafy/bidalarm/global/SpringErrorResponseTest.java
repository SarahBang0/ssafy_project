package com.ssafy.bidalarm.global;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.config.JacksonConfig;
import com.ssafy.bidalarm.global.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/** D-52 4번: Spring이 상태를 정한 오류는 상태를 그대로 두고 본문 모양만 공통 응답으로 맞춘다. */
@WebMvcTest(controllers = TestApiController.class)
@Import({GlobalExceptionHandler.class, JacksonConfig.class})
@ExtendWith(OutputCaptureExtension.class)
class SpringErrorResponseTest {

  private static final String MESSAGE = "요청을 처리할 수 없습니다.";

  @Autowired MockMvc mockMvc;

  @Test
  void 없는_주소는_404_NOT_FOUND이고_ERROR로그가_없다(CapturedOutput output) throws Exception {
    mockMvc
        .perform(get("/test/no-such-path"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.data").value(nullValue()))
        .andExpect(jsonPath("$.error.code").value("NOT_FOUND"))
        .andExpect(jsonPath("$.error.message").value(MESSAGE));

    assertThat(output.getAll().lines().filter(l -> l.contains("GlobalExceptionHandler")))
        .noneMatch(l -> l.contains("ERROR"));
  }

  @Test
  void 지원하지_않는_메서드는_405_METHOD_NOT_ALLOWED이고_ERROR로그가_없다(CapturedOutput output) throws Exception {
    mockMvc
        .perform(delete("/test/ok"))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(header().exists("Allow"))
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.data").value(nullValue()))
        .andExpect(jsonPath("$.error.code").value("METHOD_NOT_ALLOWED"))
        .andExpect(jsonPath("$.error.message").value(MESSAGE));

    assertThat(output.getAll().lines().filter(l -> l.contains("GlobalExceptionHandler")))
        .noneMatch(l -> l.contains("ERROR"));
  }
}
