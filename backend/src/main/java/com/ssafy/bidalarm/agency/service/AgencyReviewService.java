package com.ssafy.bidalarm.agency.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.ssafy.bidalarm.agency.dto.AgencyReviewInsert;
import com.ssafy.bidalarm.agency.dto.AgencyReviewItem;
import com.ssafy.bidalarm.agency.dto.AgencyReviewListRequest;
import com.ssafy.bidalarm.agency.dto.AgencyReviewListResponse;
import com.ssafy.bidalarm.agency.dto.AgencyReviewRatingRow;
import com.ssafy.bidalarm.agency.dto.AgencyReviewRequest;
import com.ssafy.bidalarm.agency.dto.AgencyReviewRow;
import com.ssafy.bidalarm.agency.dto.AgencyReviewSummary;
import com.ssafy.bidalarm.agency.dto.ParticipationCandidate;
import com.ssafy.bidalarm.agency.dto.ParticipationRequest;
import com.ssafy.bidalarm.agency.dto.ParticipationRow;
import com.ssafy.bidalarm.agency.dto.ReviewListItem;
import com.ssafy.bidalarm.agency.dto.ReviewListResponse;
import com.ssafy.bidalarm.agency.dto.ReviewListRow;
import com.ssafy.bidalarm.agency.dto.ReviewParticipation;
import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import com.ssafy.bidalarm.agency.mapper.AgencyReviewMapper;
import com.ssafy.bidalarm.board.dto.PostAuthor;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.client.G2bApiException;
import com.ssafy.bidalarm.global.client.G2bAwardClient;
import com.ssafy.bidalarm.global.client.G2bCallException;
import com.ssafy.bidalarm.global.client.G2bConfigException;
import com.ssafy.bidalarm.global.client.G2bFailures;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/** 기관 리뷰 쓰기. 쓰기에는 트랜잭션을 걸지 않는다(정한 것 6번). FR-REVIEW-02.1 */
@Service
public class AgencyReviewService {

  private static final Logger log = LoggerFactory.getLogger(AgencyReviewService.class);
  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final int CONTENT_MAX = 1000;
  // 평균은 1~5라 DECIMAL64(유효 16자리)의 나눗셈 오차가 5e-16 미만이다. 정확한 값이 x.x5여도
  // 마지막 한 번의 HALF_UP 반올림이 갈리지 않는다. 정밀도를 낮추면 이 보장이 깨질 수 있다.
  private static final MathContext MC = MathContext.DECIMAL64;

  private final MemberMapper memberMapper;
  private final AgencyMapper agencyMapper;
  private final AgencyReviewMapper agencyReviewMapper;
  private final G2bAwardClient g2bAwardClient;
  private final Clock clock;

  public AgencyReviewService(
      MemberMapper memberMapper,
      AgencyMapper agencyMapper,
      AgencyReviewMapper agencyReviewMapper,
      G2bAwardClient g2bAwardClient,
      Clock clock) {
    this.g2bAwardClient = g2bAwardClient;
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
        participationOf(member.companyId(), agencyCode),
        now,
        now);
  }

  /** FR-REVIEW-04.4 고를 공고 목록. */
  public List<ParticipationCandidate> participationCandidates(
      AuthMember viewer, String agencyCode) {
    MemberInfo member = memberMapper.findActiveInfoById(viewer.memberId());
    if (member == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    agencyMapper
        .findIdByCode(agencyCode)
        .orElseThrow(() -> new BusinessException(ErrorCode.AGENCY_NOT_FOUND));
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST));
    return agencyReviewMapper.findParticipationCandidates(agencyCode, member.companyId(), now);
  }

  /** FR-REVIEW-04.5 참가 확인. 조달청 호출은 트랜잭션 밖이고, 사업자번호는 로그·예외에 넣지 않는다. */
  public boolean verifyParticipation(
      AuthMember viewer, String agencyCode, ParticipationRequest request) {
    MemberInfo member = memberMapper.findActiveInfoById(viewer.memberId());
    if (member == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    agencyMapper
        .findIdByCode(agencyCode)
        .orElseThrow(() -> new BusinessException(ErrorCode.AGENCY_NOT_FOUND));
    String bidNo = request == null ? null : request.bidNo();
    if (bidNo == null || bidNo.isBlank() || bidNo.length() > 20) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    String bidAgencyCode =
        agencyReviewMapper
            .findPickableAgencyCode(bidNo, agencyCode, now)
            .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT, "참가를 확인할 수 없는 공고예요"));
    String businessNo = agencyReviewMapper.findBusinessNo(member.companyId()).orElse(null);
    if (businessNo == null) {
      throw new BusinessException(ErrorCode.BUSINESS_NO_REQUIRED);
    }
    if (agencyReviewMapper.countParticipation(member.companyId(), bidNo) > 0) {
      return true;
    }
    List<String> bidders;
    try {
      bidders = g2bAwardClient.fetchBidderBiznos(bidNo);
    } catch (G2bCallException | G2bApiException | G2bConfigException e) {
      log.warn("참가 확인 조달청 실패: bidNo={} {}", bidNo, G2bFailures.describe(e));
      throw new BusinessException(ErrorCode.G2B_UNAVAILABLE);
    }
    // 저장된 번호(USER-03 정리)와 Client 결과(04.2 정리) 모두 하이픈 없는 10자리다.
    boolean found = bidders.contains(businessNo);
    if (!found) {
      return false;
    }
    try {
      agencyReviewMapper.insertParticipation(member.companyId(), bidNo, bidAgencyCode, now);
    } catch (DuplicateKeyException e) {
      // 동시 요청이 먼저 넣었다. 성공으로 본다.
    }
    return true;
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
        participationOf(row.companyId(), row.agencyCode()),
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
    ListParams p = ListParams.of(request, false);
    String sort = p.sort();
    int page = p.page();
    int size = p.size();
    long agencyId =
        agencyMapper
            .findIdByCode(agencyCode)
            .orElseThrow(() -> new BusinessException(ErrorCode.AGENCY_NOT_FOUND));
    long offset = (long) (page - 1) * size;
    List<AgencyReviewRow> rows = agencyReviewMapper.findPage(agencyId, sort, size, offset);
    Map<String, ReviewParticipation> participations =
        participations(rows.stream().map(AgencyReviewRow::companyId).toList());
    List<AgencyReviewItem> items =
        rows.stream()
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
                      participations.get(participationKey(r.companyId(), r.agencyCode())),
                      r.createdAt(),
                      r.updatedAt());
                })
            .toList();
    return new AgencyReviewListResponse(items, page, size, agencyReviewMapper.count(agencyId));
  }

  /** FR-REVIEW-06.1 전체 리뷰 목록. */
  public ReviewListResponse listAll(AuthMember viewer, AgencyReviewListRequest request) {
    ListParams p = ListParams.of(request, true);
    String q = searchTerm(request.q());
    return toListResponse(viewer, p.sort(), q, null, p.page(), p.size());
  }

  /** FR-MYPAGE-02.3 내가 쓴 리뷰 한 쪽. 값 검사·탈퇴 확인은 부르는 쪽이 한다. 한 줄은 전체 리뷰 목록과 같다. */
  public ReviewListResponse listMine(AuthMember viewer, int page, int size) {
    return toListResponse(viewer, "latest", null, viewer.memberId(), page, size);
  }

  private ReviewListResponse toListResponse(
      AuthMember viewer, String sort, String q, Long memberId, int page, int size) {
    long offset = (long) (page - 1) * size;
    List<ReviewListRow> rows = agencyReviewMapper.findAllPage(sort, q, memberId, size, offset);
    Map<String, ReviewParticipation> participations =
        participations(rows.stream().map(ReviewListRow::companyId).toList());
    List<ReviewListItem> items =
        rows.stream()
            .map(
                r -> {
                  PostAuthor author =
                      PostAuthor.of(r.memberStatus(), r.companyId(), r.companyName());
                  boolean mine =
                      !author.withdrawn() && viewer != null && viewer.memberId() == r.memberId();
                  return new ReviewListItem(
                      r.id(),
                      r.agencyCode(),
                      r.agencyName(),
                      r.ratingChange(),
                      r.ratingPayment(),
                      r.ratingCommunication(),
                      ReviewSummaryLine.of(r.content()),
                      new AgencyReviewItem.Author(
                          author.companyId(), author.companyName(), author.withdrawn()),
                      mine,
                      participations.get(participationKey(r.companyId(), r.agencyCode())),
                      r.createdAt(),
                      r.updatedAt());
                })
            .toList();
    return new ReviewListResponse(items, page, size, agencyReviewMapper.countAll(q, memberId));
  }

  private static String participationKey(Long companyId, String agencyCode) {
    return companyId + "|" + agencyCode;
  }

  private ReviewParticipation participationOf(Long companyId, String agencyCode) {
    return participations(List.of(companyId)).get(participationKey(companyId, agencyCode));
  }

  /**
   * FR-REVIEW-04.3 회사·기관 코드마다 배지 공고를 고른다. bid_notice에 있는 이력 중 개찰 시각이 늦은 것(NULL은 맨 뒤), 같으면 공고번호가 작은
   * 것. otherCount는 그 회사·기관 이력 수 - 1. 고를 공고가 없으면 키가 없다(null).
   */
  private Map<String, ReviewParticipation> participations(List<Long> companyIds) {
    List<Long> ids = companyIds.stream().distinct().toList();
    if (ids.isEmpty()) {
      return Map.of();
    }
    Comparator<ParticipationRow> order =
        Comparator.comparing(
                ParticipationRow::openAt, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(ParticipationRow::bidNo);
    Map<String, List<ParticipationRow>> grouped =
        agencyReviewMapper.findParticipations(ids).stream()
            .collect(Collectors.groupingBy(r -> participationKey(r.companyId(), r.agencyCode())));
    Map<String, ReviewParticipation> result = new HashMap<>();
    grouped.forEach(
        (key, rows) ->
            rows.stream()
                .filter(r -> r.title() != null)
                .min(order)
                .ifPresent(
                    best ->
                        result.put(
                            key,
                            new ReviewParticipation(best.bidNo(), best.title(), rows.size() - 1))));
    return result;
  }

  /** FR-REVIEW-06.3 검색어. 공백을 뺀 뒤 비면 null, 100자(코드포인트) 넘으면 400. LIKE 특수문자는 '!'로 막는다. */
  private static String searchTerm(String raw) {
    if (raw == null) {
      return null;
    }
    String q = raw.strip();
    if (q.isEmpty()) {
      return null;
    }
    if (q.codePointCount(0, q.length()) > 100) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    return q.replace("!", "!!").replace("%", "!%").replace("_", "!_");
  }

  private record ListParams(String sort, int page, int size) {
    static ListParams of(AgencyReviewListRequest request, boolean allowRatingAsc) {
      String sort = request.sort() == null || request.sort().isEmpty() ? "latest" : request.sort();
      int page = request.page() == null ? 1 : request.page();
      int size = request.size() == null ? 20 : request.size();
      boolean sortOk =
          "latest".equals(sort)
              || "rating".equals(sort)
              || (allowRatingAsc && "rating_asc".equals(sort));
      if (!sortOk || page < 1 || size < 1 || size > 100) {
        throw new BusinessException(ErrorCode.INVALID_INPUT);
      }
      return new ListParams(sort, page, size);
    }
  }

  /** FR-REVIEW-03.1 리뷰 요약. */
  public AgencyReviewSummary summary(String agencyCode) {
    long agencyId =
        agencyMapper
            .findIdByCode(agencyCode)
            .orElseThrow(() -> new BusinessException(ErrorCode.AGENCY_NOT_FOUND));
    return summarize(agencyReviewMapper.findRatings(agencyId));
  }

  /**
   * FR-REVIEW-01.4 기관 상세용 요약. 기관 코드로 바로 읽어 AgencyMapper를 거치지 않는다.
   *
   * <p>코드를 거른 뒤에만 부른다. findRatingsByCode는 {@code a.code = #{code}}만 보므로 MySQL(utf8mb4_bin, PAD
   * SPACE)에서는 {@code "A1 "}로도 A1의 리뷰가 나온다. 지금은 AgencyService.getDetail이 찾은 코드를 equals로 거른 뒤에 부른다
   * (#773 리뷰).
   */
  public AgencyReviewSummary summaryByCode(String agencyCode) {
    return summarize(agencyReviewMapper.findRatingsByCode(agencyCode));
  }

  private AgencyReviewSummary summarize(List<AgencyReviewRatingRow> allRows) {
    List<AgencyReviewRatingRow> rows =
        allRows.stream().filter(AgencyReviewRatingRow::verified).toList();
    Map<Long, List<AgencyReviewRatingRow>> byCompany =
        rows.stream().collect(Collectors.groupingBy(AgencyReviewRatingRow::companyId));
    AgencyReviewSummary.Distributions distributions =
        new AgencyReviewSummary.Distributions(
            distribution(rows, AgencyReviewRatingRow::ratingChange),
            distribution(rows, AgencyReviewRatingRow::ratingPayment),
            distribution(rows, AgencyReviewRatingRow::ratingCommunication));
    if (rows.isEmpty()) {
      return new AgencyReviewSummary(
          allRows.size(),
          0,
          0,
          new AgencyReviewSummary.Averages(null, null, null, null),
          distributions);
    }
    BigDecimal change = rawAverage(byCompany, AgencyReviewRatingRow::ratingChange);
    BigDecimal payment = rawAverage(byCompany, AgencyReviewRatingRow::ratingPayment);
    BigDecimal communication = rawAverage(byCompany, AgencyReviewRatingRow::ratingCommunication);
    BigDecimal overall = change.add(payment).add(communication).divide(BigDecimal.valueOf(3), MC);
    return new AgencyReviewSummary(
        allRows.size(),
        rows.size(),
        byCompany.size(),
        new AgencyReviewSummary.Averages(
            oneDecimal(change),
            oneDecimal(payment),
            oneDecimal(communication),
            oneDecimal(overall)),
        distributions);
  }

  private BigDecimal oneDecimal(BigDecimal value) {
    return value.setScale(1, RoundingMode.HALF_UP);
  }

  /** FR-REVIEW-03.2 별점 1~5마다 리뷰 개수. 없는 별점은 0, 키 순서는 1→5. */
  private Map<String, Long> distribution(
      List<AgencyReviewRatingRow> rows, ToIntFunction<AgencyReviewRatingRow> rating) {
    Map<String, Long> counts = new LinkedHashMap<>();
    for (int star = 1; star <= 5; star++) {
      counts.put(String.valueOf(star), 0L);
    }
    for (AgencyReviewRatingRow row : rows) {
      counts.merge(String.valueOf(rating.applyAsInt(row)), 1L, Long::sum);
    }
    return counts;
  }

  /** 회사마다 평균을 낸 뒤 그 평균들의 평균. 반올림하지 않은 값 (반올림은 마지막에 한 번). */
  private BigDecimal rawAverage(
      Map<Long, List<AgencyReviewRatingRow>> byCompany,
      ToIntFunction<AgencyReviewRatingRow> rating) {
    BigDecimal sum = BigDecimal.ZERO;
    for (List<AgencyReviewRatingRow> group : byCompany.values()) {
      long total = group.stream().mapToInt(rating).sum();
      sum = sum.add(BigDecimal.valueOf(total).divide(BigDecimal.valueOf(group.size()), MC));
    }
    return sum.divide(BigDecimal.valueOf(byCompany.size()), MC);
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
