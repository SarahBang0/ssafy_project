package com.ssafy.bidalarm.global.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class G2bLimitClientConfigTest {

  private static final String OK_BODY =
      "{\"response\":{\"header\":{\"resultCode\":\"00\",\"resultMsg\":\"정상\"},"
          + "\"body\":{\"items\":[],\"numOfRows\":10,\"pageNo\":1,\"totalCount\":0}}}";

  // 10 ②
  @Test
  void 입찰공고_주소_설정을_바꾸면_제한_Client도_바뀐_주소로_요청한다() throws IOException {
    // Given
    AtomicReference<String> path = new AtomicReference<>();
    HttpServer http =
        HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    http.createContext(
        "/",
        exchange -> {
          path.set(exchange.getRequestURI().getRawPath());
          byte[] bytes = OK_BODY.getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().add("Content-Type", "application/json");
          exchange.sendResponseHeaders(200, bytes.length);
          exchange.getResponseBody().write(bytes);
          exchange.close();
        });
    http.start();
    try {
      String baseUrl = "http://127.0.0.1:" + http.getAddress().getPort() + "/changed/base";
      ApplicationContextRunner runner =
          new ApplicationContextRunner()
              .withInitializer(
                  context ->
                      context
                          .getBeanFactory()
                          .setConversionService(ApplicationConversionService.getSharedInstance()))
              .withPropertyValues("g2b.base-url=" + baseUrl, "g2b.service-key=key")
              .withUserConfiguration(G2bClientConfig.class, G2bLimitClientConfig.class);

      // When & Then
      runner.run(
          context -> {
            assertThat(context).hasNotFailed();
            context
                .getBean(G2bLimitClient.class)
                .fetchRegionPage("202610160000", "202610162359", 1, 10);
            assertThat(path.get()).isEqualTo("/changed/base/getBidPblancListInfoPrtcptPsblRgn");
          });
    } finally {
      http.stop(0);
    }
  }
}
