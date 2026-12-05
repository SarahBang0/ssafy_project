package com.ssafy.bidalarm.agency.mapper;

import com.ssafy.bidalarm.agency.dto.AgencyDetail;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AgencyMapper {

  /** 코드가 없을 때만 (코드, 이름) 한 행을 넣는다. 이미 있으면 아무것도 바꾸지 않는다. FR-REVIEW-01.1 */
  void insertIfAbsent(@Param("code") String code, @Param("name") String name);

  /** 공고에 있는데 agency에 없는 코드만 코드마다 한 행씩 넣고 넣은 행 수를 돌려준다. FR-REVIEW-01.5 */
  int fillFromNotices();

  /** 받은 코드 그대로(대소문자·공백 구분) 기관을 찾는다. FR-REVIEW-01.2 */
  Optional<AgencyDetail> findByCode(@Param("code") String code);
}
