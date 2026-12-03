package com.shahbazcom.sales.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Shared base for every test that needs a real Postgres. Flyway runs automatically when the
 * Spring context starts, so every subclass implicitly smoke-tests all 9 migrations.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class AbstractIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16").withDatabaseName("sales_db_test");

    @Autowired
    protected TestRestTemplate restTemplate;

    @DynamicPropertySource
    static void registerDynamicProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("app.jwt.secret", () -> "test-only-secret-at-least-32-bytes-long-xxxxx");
        // The scheduled outbox processor would otherwise race every integration test that posts
        // a sale (SalesAndPaymentsIntegrationTest), attempting real SMTP/WhatsApp calls non-
        // deterministically mid-test. EmailSenderIntegrationTest re-enables it explicitly against
        // an embedded GreenMail server; OutboxProcessingServiceTest covers the logic via mocks.
        registry.add("app.outbox.processing.enabled", () -> "false");
        // Keeps each context's own connection footprint small - not a fix for CI's real failure
        // mode (the Postgres container itself being killed under memory pressure, addressed via
        // the Surefire JVM heap cap in pom.xml instead), just cheap, harmless headroom.
        registry.add("spring.datasource.hikari.maximum-pool-size", () -> "5");
        registry.add("spring.datasource.hikari.minimum-idle", () -> "1");
    }

    /**
     * The default JDK HttpURLConnection-based factory cannot retry a POST that receives a
     * 401/403 response ("cannot retry due to server authentication, in streaming mode") -
     * every test in this suite that hits a 401/403 path needs Apache HttpClient5 instead.
     */
    @BeforeEach
    void useHttpClient5RequestFactory() {
        restTemplate.getRestTemplate().setRequestFactory(new HttpComponentsClientHttpRequestFactory());
    }
}
