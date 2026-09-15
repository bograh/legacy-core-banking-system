# CBS Modernisation Roadmap

> Status: **proposed, not started.** Nothing in this document has been carried out yet. The codebase
> is still on the stack listed under "Current state".

## Current state (v4.7)

| Area | Today |
|---|---|
| Language | Java 8 |
| Framework | Spring Boot 2.3.12 (Spring Framework 5.2, Spring Security 5.3). End of OSS support since 2021 |
| Namespace | `javax.*` (persistence, servlet, validation) |
| Web | Spring MVC REST plus JSP views (JSTL, scriptlets), WAR packaging |
| Config | Annotations plus `legacy-context.xml` (`@ImportResource`), magic constants in `Constants` |
| Persistence | Spring Data JPA, Hibernate 5.4, H2 (dev), MySQL 5.7 (prod), schema by `ddl-auto` |
| Security | `WebSecurityConfigurerAdapter`, in-memory users, `{noop}` passwords, HTTP Basic plus form login |
| Scheduling | 9 `@Scheduled` jobs in-process (interest, fees, maturities, arrears, standing orders, clearing, EOD...), no distributed locking |
| Logging | Log4j2 2.17 via the SLF4J and log4j 1.2 bridges |
| Tests | JUnit 4, `SpringRunner`, `@SpringBootTest` against in-memory H2 |
| Build | Maven, no wrapper, no CI quality gates |

## Target state

| Area | Target |
|---|---|
| Language | **Java 21 LTS** (Java 17 as the intermediate step) |
| Framework | **Spring Boot 3.x** (Spring Framework 6, Spring Security 6) |
| Namespace | **`jakarta.*`** |
| Web | REST only (JSON), with a separate SPA or server-side templates (Thymeleaf) if a UI is still needed. Executable JAR |
| Config | No XML. `@ConfigurationProperties` for fees, limits and cron, profile-specific YAML |
| Persistence | Hibernate 6, **Flyway** migrations, MySQL 8 / PostgreSQL, explicit fetch plans |
| Security | `SecurityFilterChain` bean, `requestMatchers`, method security, external IdP (OIDC) and hashed credentials |
| Scheduling | ShedLock or a proper job runner (Spring Batch / external scheduler) with idempotency keys |
| Logging | SLF4J plus Logback or Log4j2 directly, structured JSON logs, remove the log4j 1.2 bridge |
| Tests | **JUnit 5** (Jupiter), **Testcontainers** for MySQL/Postgres, ArchUnit for layering rules |
| Build | Maven wrapper, CI (build, test, coverage, dependency scanning) |

## Phases

### Phase 0: safety net (before any upgrade)
- Fix the open P1/P2 production issues in `docs/issues/` and write an RCA for each.
- Add characterisation tests around money movement (deposit, withdrawal, transfer, interest,
  statements), including concurrency tests.
- Add the Maven wrapper and a CI pipeline. Record a baseline of test count and coverage.
- Replace `ddl-auto` with Flyway: baseline migration from the current schema, and convert `data.sql`
  to migration or test fixtures.

### Phase 1: Java 17
- Build and run on JDK 17 while still on Boot 2.x (upgrade to Boot 2.7 first, the last 2.x line).
- Fix illegal-reflective-access warnings and update Hibernate, ByteBuddy and Mockito as needed.
- Replace `java.util.Date` / `Calendar` / `SimpleDateFormat` with `java.time` (`LocalDate`,
  `Instant`, `YearMonth`) throughout the domain and DTOs.

### Phase 2: JUnit 5
- Migrate tests from JUnit 4 to Jupiter (`@RunWith(SpringRunner)` to nothing, `@Test(expected=…)` to
  `assertThrows`).
- Introduce **Testcontainers** (MySQL) for repository and integration tests. Keep H2 only for fast
  unit-level slices, if at all.

### Phase 3: Spring Boot 3 / jakarta
- Upgrade to Boot 3.x (requires Java 17+).
- Migrate `javax.persistence`, `javax.validation` and `javax.servlet` to `jakarta.*` (OpenRewrite
  recipe `org.openrewrite.java.spring.boot3.UpgradeSpringBoot_3_x`).
- Replace `WebSecurityConfigurerAdapter` with a `SecurityFilterChain` bean and `antMatchers` with
  `requestMatchers`. Review every rule against an explicit endpoint/role matrix.
- Rename properties (`spring.datasource.initialization-mode` to `spring.sql.init.mode`, and so on).

### Phase 4: remove legacy web and config
- **Remove the JSP pages**, JSTL and `tomcat-embed-jasper`. Switch packaging from WAR to JAR and drop
  `SpringBootServletInitializer`.
- **Remove `legacy-context.xml`** and `@ImportResource`. Make `FeeSchedule` a
  `@ConfigurationProperties` bean. Make sure each scheduled job is registered exactly once.
- Move constants and magic numbers (fees, limits, rates, cron) into typed configuration.
- Split `AccountService` into `CustomerService`, `AccountService` and `AccountQueryService`. Unify
  `dao/` and `repository/`, and `util/` and `utils/`.
- Constructor injection everywhere (remove field `@Autowired`).

### Phase 5: Java 21 and beyond
- Move to Java 21 LTS. Consider records for DTOs, virtual threads for I/O-bound endpoints, and
  pattern matching.
- Observability: Micrometer metrics for transfers, interest runs, EOD and statement latency, plus tracing.
- Split the monolith along the module seams that already exist (deposits, lending, cards, payments,
  GL), but only after Phases 0 to 4. Shared tables (`ACCOUNT`, `ACCT_TXN`) are the hard part.
- Externalise identity (OIDC) and remove the in-memory users.

## Risks and notes
- Money handling: standardise on `BigDecimal` end to end (API to DB) as part of the DTO cleanup.
- Data migration from MySQL 5.7 to 8 needs a rehearsal against a production snapshot.
- The WAR is still deployed to shared branch Tomcats. Moving to an executable JAR needs a deployment
  change agreed with Infrastructure.
- Spring Boot 2.3 has been out of support for years, so treat Phases 0 to 3 as security work, not
  just tech-debt cleanup.
