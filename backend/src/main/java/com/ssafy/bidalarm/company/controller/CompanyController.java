package com.ssafy.bidalarm.company.controller;

import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.company.dto.CompanyConditionsRequest;
import com.ssafy.bidalarm.company.dto.CompanyMemberItem;
import com.ssafy.bidalarm.company.dto.CompanyProfile;
import com.ssafy.bidalarm.company.dto.CompanyProfileRequest;
import com.ssafy.bidalarm.company.dto.InviteCode;
import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.company.service.CompanyInviteCodeService;
import com.ssafy.bidalarm.company.service.CompanyMemberService;
import com.ssafy.bidalarm.company.service.CompanyProfileService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 회사 프로필·조건 API. FR-USER-03.2·03.4·03.5·04.1 */
@RestController
@RequestMapping("/api/companies")
public class CompanyController {

  private static final String REQUEST_EXAMPLE =
      """
      {"name": "가나다소프트", "businessNo": "123-45-67890", "region": "경기도 수원시", "industry": "소프트웨어 개발",
       "scale": "SME", "directProduction": true, "directProductionItems": "소프트웨어 개발", "licenses": [{"code": "1468"}]}
      """;

  private static final String SAVED_EXAMPLE =
      """
      {"success": true,
       "data": {"id": 1, "name": "가나다소프트", "businessNo": "1234567890", "region": "경기도 수원시",
                "industry": "소프트웨어 개발", "scale": "SME", "directProduction": true, "directProductionItems": "소프트웨어 개발",
                "licenses": [{"code": "1468", "name": "소프트웨어사업자(컴퓨터관련서비스사업)"}]},
       "error": null}
      """;

  private static final String INVALID_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "INVALID_INPUT", "message": "사업자번호는 숫자 10자리로 입력해 주세요"}}
      """;

  private static final String UNAUTHORIZED_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "UNAUTHORIZED", "message": "로그인이 필요해요"}}
      """;

  private static final String FORBIDDEN_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "FORBIDDEN", "message": "대표만 수정할 수 있어요"}}
      """;

  private final CompanyConditionService conditionService;
  private final CompanyProfileService profileService;
  private final CompanyInviteCodeService inviteCodeService;

  private final CompanyMemberService memberService;

  public CompanyController(
      CompanyConditionService conditionService,
      CompanyProfileService profileService,
      CompanyInviteCodeService inviteCodeService,
      CompanyMemberService memberService) {
    this.memberService = memberService;
    this.conditionService = conditionService;
    this.profileService = profileService;
    this.inviteCodeService = inviteCodeService;
  }

  @Operation(
      summary = "초대 코드 보기: 없으면 처음 부를 때 만든다",
      description = "기업 대표(OWNER, 기업 회원)만 쓸 수 있다. 구성원·개인 회원은 403.")
  @GetMapping("/me/invite-code")
  public ApiResponse<InviteCode> inviteCode(@AuthenticationPrincipal AuthMember authMember) {
    return ApiResponse.ok(new InviteCode(inviteCodeService.getOrCreate(authMember.memberId())));
  }

  @Operation(
      summary = "초대 코드 재발급: 새 코드로 바꾼다",
      description = "기업 대표만 쓸 수 있다. 옛 코드는 더 쓸 수 없다. 5번 연속 겹치면 500.")
  @PostMapping("/me/invite-code")
  public ApiResponse<InviteCode> reissueInviteCode(@AuthenticationPrincipal AuthMember authMember) {
    return ApiResponse.ok(new InviteCode(inviteCodeService.reissue(authMember.memberId())));
  }

  @Operation(
      summary = "우리 회사 구성원 목록",
      description =
          "기업 회원(대표·구성원)만 쓸 수 있다. 개인 회원은 403. 같은 회사의 가입 상태 회원을"
              + " 대표 먼저, 그다음 합류 시각 오름차순(같으면 id 오름차순)으로 돌려준다. 페이지 없음.")
  @GetMapping("/me/members")
  public ApiResponse<List<CompanyMemberItem>> members(
      @AuthenticationPrincipal AuthMember authMember) {
    return ApiResponse.ok(memberService.list(authMember.memberId()));
  }

  @GetMapping("/me")
  public ApiResponse<CompanyProfile> profile(@AuthenticationPrincipal AuthMember authMember) {
    return ApiResponse.ok(profileService.getProfile(authMember.memberId()));
  }

  @Operation(
      summary = "회사 프로필 저장: 이름·사업자번호·소재 지역·업종",
      description =
          "요청 {\"name\", \"businessNo\", \"region\", \"industry\"}를 통째로 저장하고 저장된 프로필을 돌려준다."
              + " 이름은 필수이고 앞뒤 공백을 지운다. 사업자번호는 숫자 10자리(하이픈은 지우고 저장)이고,"
              + " 소재 지역은 정해진 목록에서만, 업종은 100자까지 쓸 수 있다."
              + " 사업자번호·지역·업종은 비우거나 null로 보내면 비운 채로 저장된다."
              + " 대표(OWNER)만 저장할 수 있고, 구성원은 403이다."
              + " 값이 올바르지 않거나 본문이 없으면 400이다."
              + " 기업 규모(scale)는 SMALL·SME·MIDDLE·LARGE 중 하나, 직접생산(directProduction)은 true·false,"
              + " 직접생산 품목(directProductionItems)은 앞뒤 공백을 뺀 200자까지의 글이고,"
              + " 비우거나 null이면 비운 채로 저장된다. 타입이 틀리면 400이다."
              + " 면허(licenses)는 20개까지 넣을 수 있고, code만 쓰며 이름은 서버 목록의 이름으로 저장한다."
              + " licenses가 없거나 null이거나 빈 배열이면 저장된 면허를 모두 지운다.",
      requestBody =
          @io.swagger.v3.oas.annotations.parameters.RequestBody(
              content =
                  @Content(
                      mediaType = "application/json",
                      examples = @ExampleObject(name = "저장 요청", value = REQUEST_EXAMPLE))),
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "저장됨 (저장된 프로필)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "저장", value = SAVED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "이름이 비었거나 사업자번호·지역·업종 형식 오류, 목록에 없는 면허·21개 이상, 본문 없음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인 안 됨, 탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "403",
            description = "대표가 아닌 구성원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "대표 아님", value = FORBIDDEN_EXAMPLE)))
      })
  @PutMapping("/me")
  public ApiResponse<CompanyProfile> saveProfile(
      @AuthenticationPrincipal AuthMember authMember,
      @RequestBody(required = false) CompanyProfileRequest request) {
    return ApiResponse.ok(profileService.saveProfile(authMember.memberId(), request));
  }

  @GetMapping("/me/conditions")
  public ApiResponse<CompanyConditions> conditions(@AuthenticationPrincipal AuthMember authMember) {
    return ApiResponse.ok(conditionService.getConditions(authMember.memberId()));
  }

  @PutMapping("/me/conditions")
  public ApiResponse<CompanyConditions> saveConditions(
      @AuthenticationPrincipal AuthMember authMember,
      @RequestBody(required = false) CompanyConditionsRequest request) {
    return ApiResponse.ok(conditionService.saveConditions(authMember.memberId(), request));
  }
}
