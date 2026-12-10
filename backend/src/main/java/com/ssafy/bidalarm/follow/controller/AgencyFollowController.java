package com.ssafy.bidalarm.follow.controller;

import com.ssafy.bidalarm.follow.dto.AgencyFollowResult;
import com.ssafy.bidalarm.follow.dto.AgencyUnfollowResult;
import com.ssafy.bidalarm.follow.service.AgencyFollowService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 기관 팔로우 API. FR-FOLLOW-03.2·03.3 */
@RestController
@RequestMapping("/api/agencies/{agencyCode}/follow")
public class AgencyFollowController {

  private static final String FOLLOW_OK_EXAMPLE =
      """
      {"success": true, "data": {"following": true, "alreadyFollowing": false}, "error": null}
      """;

  private static final String UNFOLLOW_OK_EXAMPLE =
      """
      {"success": true, "data": {"following": false}, "error": null}
      """;

  private static final String UNAUTHORIZED_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "UNAUTHORIZED", "message": "로그인이 필요해요"}}
      """;

  private static final String NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "AGENCY_NOT_FOUND", "message": "기관을 찾을 수 없어요"}}
      """;

  private final AgencyFollowService agencyFollowService;

  public AgencyFollowController(AgencyFollowService agencyFollowService) {
    this.agencyFollowService = agencyFollowService;
  }

  @Operation(
      summary = "기관 팔로우: 로그인한 회원이 기관을 팔로우한다",
      description =
          "Access 필요. 이미 팔로우 중이어도 200이고 alreadyFollowing이 true다 (여러 번 눌러도 같은 결과)."
              + " agencyCode는 받은 그대로 기관 코드와 맞춘다. 확인 순서는 Access 없음·만료·탈퇴한 회원 401,"
              + " 없는 기관 404다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "팔로우됨 (이미 팔로우 중이었으면 alreadyFollowing true)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "팔로우", value = FOLLOW_OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인하지 않았거나 Access가 만료·잘못됨, 탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "로그인 필요", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "없는 기관",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없는 기관", value = NOT_FOUND_EXAMPLE)))
      })
  @PostMapping
  public ApiResponse<AgencyFollowResult> follow(
      @PathVariable String agencyCode, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(agencyFollowService.follow(agencyCode, member));
  }

  @Operation(
      summary = "기관 팔로우 취소: 로그인한 회원이 그 기관 팔로우를 끊는다",
      description =
          "Access 필요. 팔로우하지 않은 기관이나 없는 기관 코드도 200이다 (기관을 확인하지 않는다)."
              + " 지우는 것은 Access 토큰 회원의 팔로우뿐이다. 확인 순서는 Access 없음·만료·탈퇴한 회원 401, 그다음 삭제 200이다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "취소됨 (팔로우하지 않았어도 같은 응답)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "취소", value = UNFOLLOW_OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인하지 않았거나 Access가 만료·잘못됨, 탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "로그인 필요", value = UNAUTHORIZED_EXAMPLE)))
      })
  @DeleteMapping
  public ApiResponse<AgencyUnfollowResult> unfollow(
      @PathVariable String agencyCode, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(agencyFollowService.unfollow(agencyCode, member));
  }
}
