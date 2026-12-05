package com.ssafy.bidalarm.global.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger에 Bearer(JWT) 인증 스킴을 알리고 모든 API에 적용한다. 적용(SecurityRequirement)이 없으면 Authorize에 넣은 토큰이 요청에
 * 붙지 않는다. 공개 API에도 자물쇠가 보이지만 토큰을 넣지 않으면 헤더가 가지 않는다.
 */
@Configuration
public class OpenApiConfig {

  @Bean
  public OpenAPI openApi() {
    return new OpenAPI()
        .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
        .components(
            new Components()
                .addSecuritySchemes(
                    "bearerAuth",
                    new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")));
  }
}
