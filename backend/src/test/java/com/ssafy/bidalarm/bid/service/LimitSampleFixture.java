package com.ssafy.bidalarm.bid.service;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.ssafy.bidalarm.global.client.G2bClientProperties;
import com.ssafy.bidalarm.global.client.G2bLimitClient;
import com.ssafy.bidalarm.global.client.G2bLimitPage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.hamcrest.Matchers;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** docs/samples 의 실제 응답(10/16 하루치 p1·p2)으로 가짜 Client 응답(G2bLimitPage)을 만든다. */
final class LimitSampleFixture {

  private static final Path DIR = Path.of("..", "docs", "samples", "bid");
  private static final String BGN = "202610160000";
  private static final String END = "202610162359";

  private static G2bLimitPage regionP1;
  private static G2bLimitPage regionP2;
  private static G2bLimitPage licenseP1;
  private static G2bLimitPage licenseP2;

  private LimitSampleFixture() {}

  /** 지역 1쪽(999행)과 2쪽을 돌려준다. 합쳐 1,721행, 용역만 정제하면 지역 424·면허 722 → 신규 504. */
  static synchronized G2bLimitPage regionPage(int pageNo) {
    load();
    return pageNo == 1 ? regionP1 : regionP2;
  }

  static synchronized G2bLimitPage licensePage(int pageNo) {
    load();
    return pageNo == 1 ? licenseP1 : licenseP2;
  }

  /** 지역·면허 모두 어떤 구간·쪽을 불러도 샘플 p1·p2로 응답하게 한다. */
  static void stub(G2bLimitClient client) {
    for (int pageNo = 1; pageNo <= 2; pageNo++) {
      when(client.fetchRegionPage(anyString(), anyString(), eq(pageNo), anyInt()))
          .thenReturn(regionPage(pageNo));
      when(client.fetchLicensePage(anyString(), anyString(), eq(pageNo), anyInt()))
          .thenReturn(licensePage(pageNo));
    }
  }

  /** 지역·면허 모두 0건 응답. */
  static void stubEmpty(G2bLimitClient client) {
    G2bLimitPage empty = new G2bLimitPage("00", 0, 1, 999, List.of());
    when(client.fetchRegionPage(anyString(), anyString(), anyInt(), anyInt())).thenReturn(empty);
    when(client.fetchLicensePage(anyString(), anyString(), anyInt(), anyInt())).thenReturn(empty);
  }

  private static void load() {
    if (regionP1 != null) {
      return;
    }
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    String[][] calls = {
      {"getBidPblancListInfoPrtcptPsblRgn", "1", "PrtcptPsblRgn__20261016-day-p1"},
      {"getBidPblancListInfoPrtcptPsblRgn", "2", "PrtcptPsblRgn__20261016-day-p2"},
      {"getBidPblancListInfoLicenseLimit", "1", "LicenseLimit__20261016-day-p1"},
      {"getBidPblancListInfoLicenseLimit", "2", "LicenseLimit__20261016-day-p2"},
    };
    try {
      for (String[] c : calls) {
        server
            .expect(requestTo(Matchers.containsString("/" + c[0] + "?")))
            .andExpect(queryParam("pageNo", c[1]))
            .andRespond(
                withSuccess(
                    Files.readString(
                        DIR.resolve("getBidPblancListInfo" + c[2] + ".json"),
                        StandardCharsets.UTF_8),
                    MediaType.APPLICATION_JSON));
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    G2bLimitClient real = new G2bLimitClient(builder, G2bClientProperties.defaults(), "test-key");
    regionP1 = real.fetchRegionPage(BGN, END, 1, 999);
    regionP2 = real.fetchRegionPage(BGN, END, 2, 999);
    licenseP1 = real.fetchLicensePage(BGN, END, 1, 999);
    licenseP2 = real.fetchLicensePage(BGN, END, 2, 999);
  }
}
