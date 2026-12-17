package dev.vrgovic.lv.importing;

import static org.assertj.core.api.Assertions.assertThat;

import dev.vrgovic.lv.TestcontainersConfiguration;
import dev.vrgovic.lv.importing.rule.NameKeys;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The import's name comparison ({@link NameKeys}) must treat two values as equal exactly when the
 * catalog's MySQL collation utf8mb4_0900_as_ci does, or the import would accept a file that the
 * unique keys later reject (or reject a valid one).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class CollationComparisonTest {

  private static final Logger log = LoggerFactory.getLogger(CollationComparisonTest.class);

  @Autowired JdbcTemplate jdbc;

  @ParameterizedTest(name = "{0} / {1}")
  @CsvSource({
    "Büro, büro",
    "Büro, Buro",
    "Straße, STRASSE",
    "Straße, Strasse",
    "STRAẞE, straße",
    "Ærger, Aerger",
    "ﬁnal, final",
    "Boden-Reinigung, BodenReinigung",
    "Büro 1, Büro1"
  })
  void comparisonKeyAgreesWithTheDatabaseCollation(String left, String right) {
    boolean mysqlEqual =
        jdbc.queryForObject(
            "SELECT CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_as_ci"
                + " = CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_as_ci",
            Boolean.class,
            left,
            right);
    NameKeys keys = new NameKeys();
    boolean javaEqual = keys.key(left).equals(keys.key(right));

    log.info(
        "collation pair '{}' / '{}': MySQL equal={}, Java equal={}",
        left,
        right,
        mysqlEqual,
        javaEqual);
    assertThat(javaEqual).as("Java agrees with MySQL").isEqualTo(mysqlEqual);
  }
}
