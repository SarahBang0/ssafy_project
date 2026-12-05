package com.ssafy.bidalarm.agency.controller;

import com.ssafy.bidalarm.agency.dto.AgencyDetail;
import com.ssafy.bidalarm.agency.service.AgencyService;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 기관 상세 API. FR-REVIEW-01.2 */
@RestController
@RequestMapping("/api/agencies")
public class AgencyController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {"agencyCode": "1230000", "agencyName": "국세청"},
       "error": null}
      """;

  private static final String NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "AGENCY_NOT_FOUND", "message": "기관을 찾을 수 없어요"}}
      """;

  private final AgencyService agencyService;

  public AgencyController(AgencyService agencyService) {
    this.agencyService = agencyService;
  }

  @Operation(
      summary = "기관 상세: 기관 코드로 코드·이름 조회",
      description = "로그인 없이 부른다. 코드는 받은 글자 그대로(대소문자·공백 구분) 찾고, 없으면 404.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "성공",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "상세", value = OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "기관 없음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = NOT_FOUND_EXAMPLE)))
      })
  @GetMapping("/{code}")
  public ApiResponse<AgencyDetail> getDetail(@PathVariable String code) {
    return ApiResponse.ok(agencyService.getDetail(code));
  }
}
