package com.ssafy.bidalarm.global.config;

import java.util.Properties;
import org.apache.ibatis.mapping.DatabaseIdProvider;
import org.apache.ibatis.mapping.VendorDatabaseIdProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** DB 종류를 MyBatis에 알린다. 매퍼 XML에서 _databaseId 로 H2(테스트)와 MySQL을 가른다. */
@Configuration
public class MyBatisConfig {

  @Bean
  public DatabaseIdProvider databaseIdProvider() {
    VendorDatabaseIdProvider provider = new VendorDatabaseIdProvider();
    Properties properties = new Properties();
    properties.setProperty("H2", "h2");
    properties.setProperty("MySQL", "mysql");
    provider.setProperties(properties);
    return provider;
  }
}
