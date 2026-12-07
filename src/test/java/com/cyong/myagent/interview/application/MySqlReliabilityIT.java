package com.cyong.myagent.interview.application;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.TestPropertySource;

/** Explicit opt-in; only the disposable database in test/integration/compose.yaml is used. */
@EnabledIfEnvironmentVariable(named = "RUN_DEPENDENCY_IT", matches = "true")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:13306/my_agent_it?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
        "spring.datasource.username=root", "spring.datasource.password=it-only-password",
        "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
        "spring.jpa.hibernate.ddl-auto=validate", "spring.flyway.enabled=true",
        "spring.flyway.placeholders.db_name=my_agent_it",
        "spring.data.redis.port=16379"
})
class MySqlReliabilityIT extends ReliabilityPersistenceTest { }
