package com.ssafy.bidalarm.watch.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.bidalarm.prespec.dto.PreSpecDetail;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

/** FR-PRESPEC-01.6 케이스 6: 비로그인. */
class WatchedPreSpecMarkerUnitTest {

  @Test
  void 비로그인이면_상세가_그대로이고_찜을_조회하지_않는다() {
    WatchMapper watchMapper = mock(WatchMapper.class);
    PreSpecDetail detail =
        new PreSpecDetail(
            "R26BD00271675",
            "제목",
            null,
            null,
            null,
            null,
            null,
            null,
            List.of(),
            List.of(),
            null,
            null,
            null,
            false,
            null);

    PreSpecDetail result = new WatchedPreSpecMarker(watchMapper).mark(null, detail);

    assertThat(result.watched()).isFalse();
    assertThat(result.memo()).isNull();
    assertThat(result.preSpecNo()).isEqualTo("R26BD00271675");
    verifyNoInteractions(watchMapper);
  }
}
