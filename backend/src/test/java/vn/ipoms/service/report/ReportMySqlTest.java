package vn.ipoms.service.report;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.MountableFile;
import vn.ipoms.security.UserPrincipal;

/**
 * Base of the report tests: the real application on MySQL 8.4 with the project schema (docs/db/ipoms-schema-full.sql).
 * Tests call the HTTP API, so they check the SQL and the figures without depending on how the module is split. Each test
 * runs in a transaction that is rolled back. One container serves every subclass. Docker must be running: without it
 * the tests fail, they are never skipped.
 */
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.jpa.database-platform=org.hibernate.dialect.MySQLDialect",
        "spring.jpa.properties.hibernate.jdbc.time_zone=Asia/Ho_Chi_Minh",
        "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver"})
@AutoConfigureMockMvc
@Transactional
abstract class ReportMySqlTest {

    static final String NOVEMBER = "from=2026-11-01&to=2026-11-30&compareFrom=2026-10-01&compareTo=2026-10-31";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entities;

    ReportTestData data;

    /** Runs before the application starts, so the reason is the first thing in the report. */
    @BeforeAll
    static void requireDocker() {
        if (!DockerClientFactory.instance().isDockerAvailable()) {
            throw new AssertionError("Docker is not running: the report tests need it for MySQL 8.4. Start Docker and run again.");
        }
    }

    @BeforeEach
    void insertCatalog() {
        data = new ReportTestData(jdbc);
        data.insertCatalog();
    }

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> Database.CONTAINER.getJdbcUrl());
        registry.add("spring.datasource.username", () -> "root");
        registry.add("spring.datasource.password", () -> Database.CONTAINER.getPassword());
    }

    /** Started on first use and stopped by Testcontainers when the JVM ends. */
    private static final class Database {
        static final MySQLContainer<?> CONTAINER = new MySQLContainer<>("mysql:8.4")
                .withDatabaseName("ipoms")
                .withEnv("TZ", "Asia/Ho_Chi_Minh")
                .withUrlParam("serverTimezone", "Asia/Ho_Chi_Minh")
                .withUrlParam("allowPublicKeyRetrieval", "true")
                .withUrlParam("useSSL", "false")
                .withCommand("--default-time-zone=+07:00", "--character-set-server=utf8mb4",
                        "--collation-server=utf8mb4_0900_ai_ci", "--skip-log-bin")
                .withCopyFileToContainer(MountableFile.forHostPath(Path.of("..", "docs", "db", "ipoms-schema-full.sql")),
                        "/docker-entrypoint-initdb.d/01-schema.sql");

        static {
            CONTAINER.start();
        }
    }

    /** Director with every report permission, sees amounts. */
    static UserPrincipal director() {
        var authorities = Stream.of("ROLE_DIRECTOR", "DASHBOARD_OVERVIEW_VIEW", "DASHBOARD_BLANK_VIEW", "DASHBOARD_RX_VIEW",
                "DASHBOARD_EXPORT", "PRODUCTION_REPORT_VIEW", "PRODUCTION_REPORT_EXPORT").map(SimpleGrantedAuthority::new).toList();
        return UserPrincipal.builder().id(ReportTestData.USER).username("director").enabled(true).authorities(authorities).build();
    }

    MockHttpServletResponse call(String path) {
        entities.clear(); // the test changes rows with SQL: every request reads the database again
        try {
            return mvc.perform(get(java.net.URI.create("/api/v1" + path)).with(user(director()))).andReturn().getResponse();
        } catch (Exception e) {
            throw new AssertionError(path, e);
        }
    }

    /** The {@code data} of a successful response. */
    JsonNode data(String path) {
        return body(path, 200).get("data");
    }

    JsonNode body(String path, int status) {
        MockHttpServletResponse response = call(path);
        try {
            String content = response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
            org.assertj.core.api.Assertions.assertThat(response.getStatus()).as("%s: %s", path, content).isEqualTo(status);
            return json.readTree(content);
        } catch (java.io.IOException e) {
            throw new AssertionError(path, e);
        }
    }

    /** Value of {@code field} in the row of {@code rows} whose {@code key} field is {@code value}; -1 without such a row. */
    static long valueOf(JsonNode rows, String key, String value, String field) {
        for (JsonNode row : rows) if (value.equals(row.get(key).asText())) return row.get(field).asLong();
        return -1;
    }

    static List<String> texts(JsonNode rows, String field) {
        return java.util.stream.StreamSupport.stream(rows.spliterator(), false).map(row -> row.get(field).asText()).toList();
    }
}
