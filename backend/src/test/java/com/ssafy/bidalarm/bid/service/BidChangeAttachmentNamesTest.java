package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

/** FR-DATA-06.3 원문에서 첨부 이름 읽기 (DB·스프링 없음). */
class BidChangeAttachmentNamesTest {

  private final BidChangeAttachmentNames names = new BidChangeAttachmentNames(new ObjectMapper());

  @Test
  void 주소가_있는_첨부의_이름만_번호_순서로_읽는다() {
    String raw =
        "{\"ntceSpecFileNm10\":\"열째.pdf\",\"ntceSpecDocUrl10\":\"http://a/10\","
            + "\"ntceSpecFileNm2\":\"둘째.pdf\",\"ntceSpecDocUrl2\":\"http://a/2\","
            + "\"ntceSpecFileNm1\":\"주소 없음.pdf\",\"ntceSpecDocUrl1\":\"\"}";

    assertThat(names.read(raw)).containsExactly("둘째.pdf", "열째.pdf");
  }

  @Test
  void 깨진_글자인_원문은_읽지_못해_예외가_난다() {
    assertThatThrownBy(() -> names.read("{\"ntceSpecDocUrl1\": \"http://a"))
        .isInstanceOf(IllegalStateException.class);
  }
}
