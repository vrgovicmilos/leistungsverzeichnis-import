package dev.vrgovic.lv;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * One MySQL container for the whole test run. It is started once per JVM and every Spring test
 * context (plain, MockMvc, real server) connects to the same instance, so an additional context
 * costs no extra database start. Testcontainers' Ryuk removes the container when the JVM exits.
 * Tests isolate themselves by deleting the data of the tenants they use.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

  private static final MySQLContainer MYSQL =
      new MySQLContainer(DockerImageName.parse("mysql:8.4"));

  static {
    MYSQL.start();
  }

  @Bean
  @ServiceConnection
  MySQLContainer mysqlContainer() {
    return MYSQL;
  }
}
