package com.tripcraft.operations;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class ProductionConfigurationTests {
    @Test
    void requiresNamedDatabaseSettingsWithoutEchoingValues() {
        var absent = new MockEnvironment().withProperty("TRIPCRAFT_DB_URL", "jdbc:mysql://db/tripcraft");
        assertThatThrownBy(() -> ProductionConfiguration.validate(absent))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TRIPCRAFT_DB_USERNAME", "TRIPCRAFT_DB_PASSWORD")
                .hasMessageNotContaining("jdbc:mysql://");
    }

    @Test
    void rejectsCredentialsEmbeddedInTheJdbcUrl() {
        var environment = configured().withProperty("TRIPCRAFT_DB_URL", "jdbc:mysql://db/tripcraft?password=fixture");
        assertThatThrownBy(() -> ProductionConfiguration.validate(environment))
                .hasMessageContaining("separate credentials").hasMessageNotContaining("fixture");
    }

    @Test
    void requiresAnHttpsOriginAndSecureCookies() {
        var environment = configured();
        var invalidOrigin = configured().withProperty("tripcraft.public-url", "http://tripcraft.invalid");
        var insecureCookies = configured().withProperty("server.servlet.session.cookie.secure", "false");
        assertThatCode(() -> ProductionConfiguration.validate(environment)).doesNotThrowAnyException();
        assertThatThrownBy(() -> ProductionConfiguration.validate(invalidOrigin)).hasMessageContaining("HTTPS origin");
        assertThatThrownBy(() -> ProductionConfiguration.validate(insecureCookies)).hasMessageContaining("secure session cookies");
    }

    @Test
    void requiresBothMigrationCredentialsWhenOverridden() {
        var environment = configured().withProperty("TRIPCRAFT_MIGRATION_USERNAME", "migration");
        assertThatThrownBy(() -> ProductionConfiguration.validate(environment)).hasMessageContaining("together");
    }

    private MockEnvironment configured() {
        return new MockEnvironment().withProperty("TRIPCRAFT_DB_URL", "jdbc:mysql://db/tripcraft")
                .withProperty("TRIPCRAFT_DB_USERNAME", "fixture").withProperty("TRIPCRAFT_DB_PASSWORD", "fixture")
                .withProperty("tripcraft.public-url", "https://tripcraft.invalid")
                .withProperty("server.servlet.session.cookie.secure", "true");
    }
}
