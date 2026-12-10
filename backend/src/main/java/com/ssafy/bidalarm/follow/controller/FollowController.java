package com.ssafy.bidalarm.follow.controller;

import com.ssafy.bidalarm.follow.dto.FollowResult;
import com.ssafy.bidalarm.follow.dto.UnfollowResult;
import com.ssafy.bidalarm.follow.service.FollowService;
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

/** 회사 팔로우 API. FR-FOLLOW-01.2 */
@RestController
@RequestMapping("/api/companies/{companyId}/follow")
public class FollowController {

  private static final String FOLLOW_OK_EXAMPLE =
      """
      {"success": true,
       "data": {"following": true, "alreadyFollowing": false, "followerCount": 3},
       "error": null}
      """;

  private static final String INVALID_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "INVALID_INPUT", "message": "요청 값이 올바르지 않습니다."}}
      """;

  private static final String OWN_COMPANY_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "CANNOT_FOLLOW_OWN_COMPANY", "message": "내 회사는 팔로우할 수 없어요"}}
      """;

  private static final String UNAUTHORIZED_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "UNAUTHORIZED", "message": "로그인이 필요해요"}}
      """;

  private static final String NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "COMPANY_NOT_FOUND", "message": "회사를 찾을 수 없어요"}}
      """;

  private static final String UNFOLLOW_OK_EXAMPLE =
      """
      {"success": true, "data": {"following": false, "followerCount": 2}, "error": null}
      """;

  private final FollowService followService;

  public FollowController(FollowService followService) {
    this.followService = followService;
  }

  @Operation(
      summary = "회사 팔로우: 로그인한 회원이 다른 회사를 팔로우한다",
      description =
          "Access 필요. 이미 팔로우 중이어도 200이고 alreadyFollowing이 true다 (여러 번 눌러도 같은 결과)."
              + " followerCount는 그 회사를 팔로우한 회사 수(탈퇴한 회원 제외, 같은 회사 회원 여럿은 1)다."
              + " 확인 순서는 Access 없음·만료 401, 번호가 숫자 아님·Long 초과 400, 탈퇴한 회원 401,"
              + " 내 회사 400(토큰이 아니라 회원 정보 기준), 이미 팔로우 중이면 200, 없는 회사·활성 회원이 없는 회사 404다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "팔로우됨 (이미 팔로우 중이었으면 alreadyFollowing true)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "팔로우", value = FOLLOW_OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "번호가 숫자가 아니거나 Long을 넘음, 내 회사",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = {
                      @ExampleObject(name = "잘못된 번호", value = INVALID_EXAMPLE),
                      @ExampleObject(name = "내 회사", value = OWN_COMPANY_EXAMPLE)
                    })),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인하지 않았거나 Access가 만료·잘못됨, 탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "로그인 필요", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "없는 회사, 활성 회원이 없는 회사",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없는 회사", value = NOT_FOUND_EXAMPLE)))
      })
  @PostMapping
  public ApiResponse<FollowResult> follow(
      @PathVariable long companyId, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(followService.follow(companyId, member));
  }

  @Operation(
      summary = "회사 팔로우 취소: 로그인한 회원이 그 회사 팔로우를 끊는다",
      description =
          "Access 필요. 팔로우하지 않은 회사, 활성 회원이 없는 회사, 없는 번호(0·음수 포함), 내 회사도 200이다 (회사를 확인하지 않는다)."
              + " 지우는 것은 Access 토큰 회원의 팔로우뿐이다. followerCount는 취소한 뒤 그 회사를 팔로우한 회사 수(탈퇴한 회원 제외, 같은 회사 회원 여럿은 1)다."
              + " 번호가 숫자 아님·Long 초과 400, Access 없음·만료·탈퇴한 회원 401.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "취소됨 (팔로우하지 않았어도 같은 응답)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "취소", value = UNFOLLOW_OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "번호가 숫자가 아니거나 Long을 넘음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 번호", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인하지 않았거나 Access가 만료·잘못됨, 탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "로그인 필요", value = UNAUTHORIZED_EXAMPLE)))
      })
  @DeleteMapping
  public ApiResponse<UnfollowResult> unfollow(
      @PathVariable long companyId, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(followService.unfollow(companyId, member));
  }
}
