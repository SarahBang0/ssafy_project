package com.ssafy.bidalarm.global;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.global.response.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 공통 응답·예외 처리기·날짜 형식 테스트 전용 컨트롤러. */
@RestController
@RequestMapping("/test")
class TestApiController {

  record NameRequest(@NotBlank String name) {}

  record DateData(LocalDateTime at, LocalDateTime none) {}

  @GetMapping("/ok")
  ApiResponse<Map<String, String>> ok() {
    return ApiResponse.ok(Map.of("name", "공고"));
  }

  @GetMapping("/ok-null")
  ApiResponse<Object> okNull() {
    return ApiResponse.ok(null);
  }

  @GetMapping("/business")
  ApiResponse<Object> business() {
    throw new BusinessException(ErrorCode.INVALID_INPUT);
  }

  @GetMapping("/business-message")
  ApiResponse<Object> businessMessage() {
    throw new BusinessException(ErrorCode.INVALID_INPUT, "직접 문구");
  }

  @GetMapping("/unknown")
  ApiResponse<Object> unknown() {
    throw new RuntimeException("내부 비밀");
  }

  @PostMapping("/valid")
  ApiResponse<Object> valid(@Valid @RequestBody NameRequest request) {
    return ApiResponse.ok(request.name());
  }

  @GetMapping("/type")
  ApiResponse<Object> type(@RequestParam("id") Long id) {
    return ApiResponse.ok(id);
  }

  @GetMapping("/required")
  ApiResponse<Object> required(@RequestParam("q") String q) {
    return ApiResponse.ok(q);
  }

  @GetMapping("/page")
  ApiResponse<Object> page(@RequestParam("page") @Min(1) int page) {
    return ApiResponse.ok(page);
  }

  @GetMapping("/header")
  ApiResponse<Object> header(@RequestHeader("X-Test") String h) {
    return ApiResponse.ok(h);
  }

  @GetMapping("/date")
  ApiResponse<DateData> date() {
    return ApiResponse.ok(new DateData(LocalDateTime.of(2026, 11, 30, 14, 0), null));
  }
}
