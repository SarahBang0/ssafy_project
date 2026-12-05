package com.ssafy.bidalarm.watch.mapper;

import com.ssafy.bidalarm.watch.domain.GeneratedWatchId;
import com.ssafy.bidalarm.watch.domain.WatchMemo;
import com.ssafy.bidalarm.watch.domain.WatchRef;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 공고·사전규격 찜·해제, 메모, 카드·상세 찜 여부. FR-WATCH-01.1·01.2·01.3·01.4·02.1 */
@Mapper
public interface WatchMapper {

  /** 그 회사의 해당 공고 찜. 없으면 null. */
  WatchRef findByCompanyAndBidNo(@Param("companyId") long companyId, @Param("bidNo") String bidNo);

  /** bid 테이블에 그 공고번호가 있는지. */
  boolean existsBid(@Param("bidNo") String bidNo);

  /** 단계 NOTICE로 공고 찜 행 추가. 같은 (회사, 공고)가 이미 있으면 DuplicateKeyException. 생성 id는 generated.id. */
  void insertBidWatch(
      @Param("companyId") long companyId,
      @Param("bidNo") String bidNo,
      @Param("memberId") long memberId,
      @Param("generated") GeneratedWatchId generated);

  /** 그 회사의 해당 공고 찜 행만 삭제 (없으면 0). */
  int deleteByCompanyAndBidNo(@Param("companyId") long companyId, @Param("bidNo") String bidNo);

  /** 그 회사의 해당 사전규격 찜. 없으면 null. */
  WatchRef findByCompanyAndPreSpecNo(
      @Param("companyId") long companyId, @Param("preSpecNo") String preSpecNo);

  /** pre_spec 테이블에 그 사전규격번호가 있는지. 읽기만 한다. */
  boolean existsPreSpec(@Param("preSpecNo") String preSpecNo);

  /**
   * 단계 PRE_SPEC으로 사전규격 찜 행 추가 (bid_no는 NULL). 같은 (회사, 사전규격)이 이미 있으면 DuplicateKeyException. 생성 id는
   * generated.id.
   */
  void insertPreSpecWatch(
      @Param("companyId") long companyId,
      @Param("preSpecNo") String preSpecNo,
      @Param("memberId") long memberId,
      @Param("generated") GeneratedWatchId generated);

  /** 그 회사의 해당 사전규격 찜 행만 삭제 (없으면 0). 체크리스트는 FK CASCADE로 함께 지워진다. */
  int deleteByCompanyAndPreSpecNo(
      @Param("companyId") long companyId, @Param("preSpecNo") String preSpecNo);

  /** 찜 한 건의 메모와 수정 회원만 바꾼다. memo가 null이면 메모 삭제. */
  int updateMemo(
      @Param("id") long id, @Param("memberId") long memberId, @Param("memo") String memo);

  /** 그 회사가 찜한 공고번호만 bidNos 중에서 골라 돌려준다 (IN 조회 한 번, 포기한 찜 포함, 사전규격 찜 제외). FR-WATCH-01.3 */
  List<String> findWatchedBidNos(
      @Param("companyId") long companyId, @Param("bidNos") Collection<String> bidNos);

  /** 그 회사가 찜한 사전규격번호만 preSpecNos 중에서 골라 돌려준다 (포기한 찜 포함, 공고 찜 제외). FR-MATCH-01.7 */
  List<String> findWatchedPreSpecNos(
      @Param("companyId") long companyId, @Param("preSpecNos") Collection<String> preSpecNos);

  /** 그 회사의 해당 공고 찜과 메모 (포기한 찜 포함, 사전규격 찜 제외). 없으면 null. FR-WATCH-01.4 */
  WatchMemo findMemoByCompanyAndBidNo(
      @Param("companyId") long companyId, @Param("bidNo") String bidNo);

  /** 그 회사의 해당 사전규격 찜과 메모 (포기한 찜 포함). 없으면 null. FR-PRESPEC-01.6 */
  WatchMemo findMemoByCompanyAndPreSpecNo(
      @Param("companyId") long companyId, @Param("preSpecNo") String preSpecNo);
}
