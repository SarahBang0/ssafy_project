package com.ssafy.bidalarm.agency.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.ssafy.bidalarm.agency.dto.AgencyReviewInsert;
import com.ssafy.bidalarm.agency.dto.AgencyReviewItem;
import com.ssafy.bidalarm.agency.dto.AgencyReviewListRequest;
import com.ssafy.bidalarm.agency.dto.AgencyReviewListResponse;
import com.ssafy.bidalarm.agency.dto.AgencyReviewRequest;
import com.ssafy.bidalarm.agency.dto.AgencyReviewRow;
import com.ssafy.bidalarm.agency.dto.AgencyReviewSummary;
import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import com.ssafy.bidalarm.agency.mapper.AgencyReviewMapper;
import com.ssafy.bidalarm.board.dto.PostAuthor;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/** 기관 리뷰 쓰기. 쓰기에는 트랜잭션을 걸지 않는다(정한 것 6번). FR-REVIEW-02.1 */
@Service
public class AgencyReviewService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final int CONTENT_MAX = 1000;

  private final MemberMapper memberMapper;
  private final AgencyMapper agencyMapper;
  private final AgencyReviewMapper agencyReviewMapper;
  private final Clock clock;

  public AgencyReviewService(
      MemberMapper memberMapper,
      AgencyMapper agencyMapper,
      AgencyReviewMapper agencyReviewMapper,
      Clock clock) {
    this.memberMapper = memberMapper;
    this.agencyMapper = agencyMapper;
    this.agencyReviewMapper = agencyReviewMapper;
    this.clock = clock;
  }

  public AgencyReviewItem create(
      AuthMember writer, String agencyCode, AgencyReviewRequest request) {
    MemberInfo member = memberMapper.findActiveInfoById(writer.memberId());
    if (member == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    long agencyId =
        agencyMapper
            .findIdByCode(agencyCode)
            .orElseThrow(() -> new BusinessException(ErrorCode.AGENCY_NOT_FOUND));
    agencyReviewMapper
        .findReviewId(writer.memberId(), agencyId)
        .ifPresent(
            id -> {
              throw alreadyExists(id);
            });
    if (request == null) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    int change = rating(request.ratingChange());
    int payment = rating(request.ratingPayment());
    int communication = rating(request.ratingCommunication());
    String content = content(request.content());

    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    AgencyReviewInsert insert =
        new AgencyReviewInsert(
            agencyId, writer.memberId(), change, payment, communication, content, now);
    try {
      agencyReviewMapper.insert(insert);
    } catch (DuplicateKeyException e) {
      Long existing =
          agencyReviewMapper.findReviewId(writer.memberId(), agencyId).orElseThrow(() -> e);
      throw alreadyExists(existing);
    }
    return new AgencyReviewItem(
        insert.getId(),
        change,
        payment,
        communication,
        content,
        new AgencyReviewItem.Author(member.companyId(), member.companyName(), false),
        true,
        now,
        now);
  }

  /** FR-REVIEW-02.3 리뷰 고치기. 단일 UPDATE라 트랜잭션은 걸지 않는다. */
  public AgencyReviewItem update(AuthMember editor, long reviewId, AgencyReviewRequest request) {
    MemberInfo member = memberMapper.findActiveInfoById(editor.memberId());
    if (member == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    long ownerId =
        agencyReviewMapper
            .findOwnerId(reviewId)
            .orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
    if (ownerId != editor.memberId()) {
      throw new BusinessException(ErrorCode.FORBIDDEN, "내가 쓴 리뷰만 고칠 수 있어요");
    }
    if (request == null) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    int change = rating(request.ratingChange());
    int payment = rating(request.ratingPayment());
    int communication = rating(request.ratingCommunication());
    String content = content(request.content());

    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    int changed =
        agencyReviewMapper.update(
            reviewId, editor.memberId(), change, payment, communication, content, now);
    if (changed == 0) {
      throw new BusinessException(ErrorCode.REVIEW_NOT_FOUND);
    }
    AgencyReviewRow row = agencyReviewMapper.findRow(reviewId);
    if (row == null) {
      throw new BusinessException(ErrorCode.REVIEW_NOT_FOUND);
    }
    return new AgencyReviewItem(
        row.id(),
        row.ratingChange(),
        row.ratingPayment(),
        row.ratingCommunication(),
        row.content(),
        new AgencyReviewItem.Author(member.companyId(), member.companyName(), false),
        true,
        row.createdAt(),
        row.updatedAt());
  }

  /** FR-REVIEW-02.4 리뷰 지우기. 단일 DELETE라 트랜잭션은 걸지 않는다. */
  public void delete(AuthMember deleter, long reviewId) {
    if (memberMapper.findActiveInfoById(deleter.memberId()) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    long ownerId =
        agencyReviewMapper
            .findOwnerId(reviewId)
            .orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
    if (ownerId != deleter.memberId()) {
      throw new BusinessException(ErrorCode.FORBIDDEN, "내가 쓴 리뷰만 지울 수 있어요");
    }
    if (agencyReviewMapper.delete(reviewId, deleter.memberId()) == 0) {
      throw new BusinessException(ErrorCode.REVIEW_NOT_FOUND);
    }
  }

  public AgencyReviewListResponse list(
      AuthMember viewer, String agencyCode, AgencyReviewListRequest request) {
    String sort = request.sort() == null || request.sort().isEmpty() ? "latest" : request.sort();
    int page = request.page() == null ? 1 : request.page();
    int size = request.size() == null ? 20 : request.size();
    if (!("latest".equals(sort) || "rating".equals(sort)) || page < 1 || size < 1 || size > 100) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    long agencyId =
        agencyMapper
            .findIdByCode(agencyCode)
            .orElseThrow(() -> new BusinessException(ErrorCode.AGENCY_NOT_FOUND));
    long offset = (long) (page - 1) * size;
    List<AgencyReviewItem> items =
        agencyReviewMapper.findPage(agencyId, sort, size, offset).stream()
            .map(
                r -> {
                  PostAuthor author =
                      PostAuthor.of(r.memberStatus(), r.companyId(), r.companyName());
                  boolean mine =
                      !author.withdrawn() && viewer != null && viewer.memberId() == r.memberId();
                  return new AgencyReviewItem(
                      r.id(),
                      r.ratingChange(),
                      r.ratingPayment(),
                      r.ratingCommunication(),
                      r.content(),
                      new AgencyReviewItem.Author(
                          author.companyId(), author.companyName(), author.withdrawn()),
                      mine,
                      r.createdAt(),
                      r.updatedAt());
                })
            .toList();
    return new AgencyReviewListResponse(items, page, size, agencyReviewMapper.count(agencyId));
  }

  /** FR-REVIEW-03.1 리뷰 요약. */
  public AgencyReviewSummary summary(String agencyCode) {
    throw new UnsupportedOperationException("FR-REVIEW-03.1 미구현");
  }

  private BusinessException alreadyExists(long reviewId) {
    return new BusinessException(
        ErrorCode.REVIEW_ALREADY_EXISTS, Map.<String, Object>of("reviewId", reviewId));
  }

  private int rating(JsonNode node) {
    if (node == null || !node.isInt() || node.intValue() < 1 || node.intValue() > 5) {
      throw new BusinessException(ErrorCode.INVALID_INPUT, "별점은 1~5로 골라 주세요");
    }
    return node.intValue();
  }

  private String content(String raw) {
    String content = raw == null ? "" : raw.strip();
    int length = content.codePointCount(0, content.length());
    if (length < 1 || length > CONTENT_MAX) {
      throw new BusinessException(ErrorCode.INVALID_INPUT, "리뷰는 1~1,000자로 입력해 주세요");
    }
    return content;
  }
}
