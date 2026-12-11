package com.ssafy.bidalarm.global.exception;

import org.springframework.http.HttpStatus;

/** 에러 코드 목록. 코드 문자열은 enum 이름. */
public enum ErrorCode {
  INVALID_INPUT(HttpStatus.BAD_REQUEST, "요청 값이 올바르지 않습니다."),
  UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요"),
  FORBIDDEN(HttpStatus.FORBIDDEN, "권한이 없어요"),
  BID_NOT_FOUND(HttpStatus.NOT_FOUND, "공고를 찾을 수 없습니다."),
  PRE_SPEC_NOT_FOUND(HttpStatus.NOT_FOUND, "사전규격을 찾을 수 없습니다."),
  WATCH_NOT_FOUND(HttpStatus.NOT_FOUND, "찜을 찾을 수 없습니다."),
  REVIEW_NOT_FOUND(HttpStatus.NOT_FOUND, "리뷰를 찾을 수 없어요"),
  AGENCY_NOT_FOUND(HttpStatus.NOT_FOUND, "기관을 찾을 수 없어요"),
  POST_NOT_FOUND(HttpStatus.NOT_FOUND, "글을 찾을 수 없어요"),
  COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "댓글을 찾을 수 없어요"),
  REVIEW_ALREADY_EXISTS(HttpStatus.CONFLICT, "이 기관에는 이미 리뷰를 썼어요"),
  COMPANY_NOT_FOUND(HttpStatus.NOT_FOUND, "회사를 찾을 수 없어요"),
  CANNOT_FOLLOW_OWN_COMPANY(HttpStatus.BAD_REQUEST, "내 회사는 팔로우할 수 없어요"),
  WATCH_GAVE_UP(HttpStatus.CONFLICT, "포기한 카드예요"),
  INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 맞지 않아요"),
  INVALID_CURRENT_PASSWORD(HttpStatus.BAD_REQUEST, "현재 비밀번호가 맞지 않아요"),
  EMAIL_MISMATCH(HttpStatus.BAD_REQUEST, "가입한 이메일과 달라요"),
  OWNER_HAS_MEMBERS(HttpStatus.CONFLICT, "구성원이 있는 대표는 탈퇴할 수 없어요"),
  BUSINESS_NO_DUPLICATED(HttpStatus.CONFLICT, "이미 등록된 사업자번호예요"),
  BUSINESS_NO_REQUIRED(HttpStatus.CONFLICT, "회사 프로필에 사업자번호를 넣어 주세요"),
  G2B_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "조달청에 연결하지 못했어요. 잠시 후 다시 시도해 주세요"),
  EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 가입된 이메일이에요"),
  INVITE_CODE_INVALID(HttpStatus.BAD_REQUEST, "초대 코드가 올바르지 않아요"),
  EMAIL_NOT_REGISTERED(HttpStatus.NOT_FOUND, "가입되지 않은 이메일이에요"),
  MAIL_SEND_FAILED(HttpStatus.SERVICE_UNAVAILABLE, "메일을 보내지 못했어요. 잠시 후 다시 시도해 주세요"),
  SUMMARY_NOT_AVAILABLE(HttpStatus.CONFLICT, "마감되거나 취소된 공고는 요약을 만들지 않습니다"),
  TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "잠시 후 다시 요청해 주세요"),
  AI_QUESTION_IN_PROGRESS(HttpStatus.TOO_MANY_REQUESTS, "답을 기다리는 질문이 있어요. 답이 나온 뒤 다시 물어봐 주세요"),
  AI_QUESTION_NOT_FOUND(HttpStatus.NOT_FOUND, "질문을 찾을 수 없어요"),
  INVALID_RESET_TOKEN(HttpStatus.BAD_REQUEST, "링크가 만료되었거나 이미 사용됐어요"),
  GOOGLE_AUTH_FAILED(HttpStatus.BAD_REQUEST, "구글 로그인에 실패했어요. 다시 시도해 주세요"),
  GOOGLE_EMAIL_NOT_VERIFIED(HttpStatus.BAD_REQUEST, "구글 계정의 이메일을 확인할 수 없어요"),
  GOOGLE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "구글에 연결하지 못했어요. 잠시 후 다시 시도해 주세요"),
  INVALID_GOOGLE_TICKET(HttpStatus.BAD_REQUEST, "시간이 지났어요. 구글 로그인을 다시 해 주세요"),
  GOOGLE_ACCOUNT_CONFLICT(HttpStatus.CONFLICT, "이미 연결된 구글 계정이 있어요"),
  NAVER_AUTH_FAILED(HttpStatus.BAD_REQUEST, "네이버 로그인에 실패했어요. 다시 시도해 주세요"),
  NAVER_EMAIL_NOT_PROVIDED(HttpStatus.BAD_REQUEST, "네이버 계정의 이메일을 받지 못했어요. 이메일 제공에 동의해 주세요"),
  NAVER_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "네이버에 연결하지 못했어요. 잠시 후 다시 시도해 주세요"),
  INVALID_NAVER_TICKET(HttpStatus.BAD_REQUEST, "시간이 지났어요. 네이버 로그인을 다시 해 주세요"),
  NAVER_ACCOUNT_CONFLICT(HttpStatus.CONFLICT, "이미 연결된 네이버 계정이 있어요"),
  NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "알림을 찾을 수 없어요"),
  INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버에서 오류가 발생했습니다.");

  private final HttpStatus status;
  private final String defaultMessage;

  ErrorCode(HttpStatus status, String defaultMessage) {
    this.status = status;
    this.defaultMessage = defaultMessage;
  }

  public HttpStatus getStatus() {
    return status;
  }

  public String getDefaultMessage() {
    return defaultMessage;
  }
}
