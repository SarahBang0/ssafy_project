package com.ssafy.bidalarm.member.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

/** FR-USER-09.5 케이스 6: 설정 기본값은 앱 true, 테스트 false. */
class MemberPurgeJobConfigTest {

  private static final String KEY = "member.purge.enabled";

  private static Properties load(Resource resource) {
    YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
    yaml.setResources(resource);
    return yaml.getObject();
  }

  // 6
  @Test
  void 앱_설정은_true다() {
    // Given: 테스트 클래스패스의 같은 이름에 가려지지 않게 앱 파일을 직접 읽는다 (gradle 테스트의 작업 폴더는 backend)
    Resource app = new FileSystemResource(Path.of("src", "main", "resources", "application.yml"));

    // When
    Properties props = load(app);

    // Then
    assertThat(props.getProperty(KEY)).isEqualTo("true");
  }

  // 6
  @Test
  void 테스트_설정은_false다() {
    // Given / When
    Properties props = load(new ClassPathResource("application.yml"));

    // Then
    assertThat(props.getProperty(KEY)).isEqualTo("false");
  }
}
