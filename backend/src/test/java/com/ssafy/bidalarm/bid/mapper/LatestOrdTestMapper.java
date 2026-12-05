package com.ssafy.bidalarm.bid.mapper;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

/** latestOrdOnly 조각을 별칭 bn 으로 끼워 보는 테스트 전용 매퍼. */
@Mapper
public interface LatestOrdTestMapper {

  List<BidNotice> findAllLatest();

  List<BidNotice> findAllLatestActive();
}
