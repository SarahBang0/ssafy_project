package com.ssafy.bidalarm.global.exception;

import com.ssafy.bidalarm.global.response.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestValueException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** 예외를 { success:false, error } 응답으로 바꾸는 공통 처리기. */
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(BusinessException.class)
  public ResponseEntity<ApiResponse<Void>> handleBusiness(BusinessException e) {
    ErrorCode code = e.getErrorCode();
    return ResponseEntity.status(code.getStatus())
        .body(ApiResponse.fail(code, e.getMessage(), e.getDetails()));
  }

  @ExceptionHandler({
    MethodArgumentNotValidException.class,
    MethodArgumentTypeMismatchException.class,
    MissingRequestValueException.class,
    HandlerMethodValidationException.class,
    HttpMessageNotReadableException.class
  })
  public ResponseEntity<ApiResponse<Void>> handleInvalidInput(Exception e) {
    ErrorCode code = ErrorCode.INVALID_INPUT;
    return ResponseEntity.status(code.getStatus())
        .body(ApiResponse.fail(code, code.getDefaultMessage()));
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiResponse<Void>> handleUnknown(Exception e) {
    if (e instanceof ErrorResponse errorResponse) {
      // Spring이 상태를 정한 오류(404·405·415 등): 상태는 그대로, 본문만 공통 형식으로.
      HttpStatus status = HttpStatus.valueOf(errorResponse.getStatusCode().value());
      return ResponseEntity.status(status)
          .headers(errorResponse.getHeaders())
          .body(ApiResponse.fail(status.name(), "요청을 처리할 수 없습니다."));
    }
    log.error("처리되지 않은 예외", e);
    ErrorCode code = ErrorCode.INTERNAL_ERROR;
    return ResponseEntity.status(code.getStatus())
        .body(ApiResponse.fail(code, code.getDefaultMessage()));
  }
}
