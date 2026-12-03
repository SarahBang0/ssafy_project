package com.ssafy.bidalarm.company.controller;

import com.ssafy.bidalarm.company.dto.LicenseList;
import com.ssafy.bidalarm.company.service.LicenseCatalog;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 면허 검색 API. FR-USER-03.6 */
@RestController
@RequestMapping("/api/licenses")
public class LicenseController {

  private static final String FOUND_EXAMPLE =
      """
      {"success": true,
       "data": {"licenses": [{"code": "0036", "name": "정보통신공사업"},
                             {"code": "4921", "name": "해외건설업(정보통신공사업)"}]},
       "error": null}
      """;

  private static final String UNAUTHORIZED_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "UNAUTHORIZED", "message": "로그인이 필요해요"}}
      """;

  private final LicenseCatalog licenseCatalog;

  public LicenseController(LicenseCatalog licenseCatalog) {
    this.licenseCatalog = licenseCatalog;
  }

  @Operation(
      summary = "면허 검색: 이름의 일부로 찾기",
      description =
          "로그인 필요. 보유 면허를 고를 때 쓴다. 공백과 대소문자를 무시하고 이름에 검색어가 든 면허를"
              + " 검색어로 시작하는 것부터 20개까지 준다."
              + " 검색어가 없거나 맞는 것이 없으면 빈 배열이다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "찾은 면허 (없으면 빈 배열)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "정보통신공사", value = FOUND_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인 필요",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE)))
      })
  @GetMapping
  public ApiResponse<LicenseList> search(
      @Parameter(description = "면허 이름의 일부", example = "정보통신공사") @RequestParam(required = false)
          String keyword) {
    return ApiResponse.ok(new LicenseList(licenseCatalog.search(keyword)));
  }
}
