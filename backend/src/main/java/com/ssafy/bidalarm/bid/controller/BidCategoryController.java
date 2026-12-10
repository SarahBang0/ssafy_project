package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.dto.BidCategoryFilterRequest;
import com.ssafy.bidalarm.bid.dto.BidCategoryResponse;
import com.ssafy.bidalarm.bid.service.BidCategoryService;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 분류 목록 API. FR-BID-02.20 */
@RestController
@RequestMapping("/api/bids")
public class BidCategoryController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {
         "groups": [
           {"largeName": "ICT 서비스", "count": 3,
            "categories": [{"name": "SW 및 시스템 개발", "count": 3}]},
           {"largeName": null, "count": 1,
            "categories": [{"name": "기타 용역", "count": 1}]}],
         "collectedAt": "2026-12-03T08:00:00+09:00"},
       "error": null}
      """;

  private final BidCategoryService bidCategoryService;

  public BidCategoryController(BidCategoryService bidCategoryService) {
    this.bidCategoryService = bidCategoryService;
  }

  @Operation(
      summary = "분류 목록: 대분류로 묶은 중분류와 마감 전 공고 건수",
      description =
          "로그인 없이 부른다. 공고 검색과 같은 조건(keyword·agency·agencyCode·minPrice·maxPrice·closeFrom·closeTo·negotiation·includeClosed)으로 센다. category·page·size·sort는 무시하고, 잘못된 값은 400. 조건이 없으면 마감 전 전체다. 대분류로 묶고, 그 안은 마감 전 공고가 많은 순으로 나온다. "
              + "대분류가 없는 묶음은 largeName이 null(화면 「기타」)이며 맨 끝에 온다. "
              + "건수는 마감 전(마감 시각이 지금 이후이거나 없음) 최신 차수·취소 제외 공고 수다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "성공",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "분류 목록", value = OK_EXAMPLE)))
      })
  @GetMapping("/categories")
  public ApiResponse<BidCategoryResponse> getCategories(@Valid BidCategoryFilterRequest filter) {
    return ApiResponse.ok(bidCategoryService.read(filter));
  }
}
