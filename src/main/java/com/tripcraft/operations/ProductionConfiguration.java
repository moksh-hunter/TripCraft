package com.tripcraft.operations;

import java.net.URI;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

@Configuration(proxyBeanMethods = false)
@Profile("production")
class ProductionConfiguration {
    private static final List<String> DATABASE_SETTINGS = List.of(
            "TRIPCRAFT_DB_URL", "TRIPCRAFT_DB_USERNAME", "TRIPCRAFT_DB_PASSWORD");
    private static final Pattern JDBC_CREDENTIALS = Pattern.compile("(?i)[?&;](user|password)=");

    @Bean
    static BeanFactoryPostProcessor validateProductionConfiguration(Environment environment) {
        return beanFactory -> validate(environment);
    }

    static void validate(Environment environment) {
        var missing = DATABASE_SETTINGS.stream().filter(name -> !present(environment, name)).toList();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Production requires environment settings: " + String.join(", ", missing));
        }
        String jdbc = environment.getRequiredProperty("TRIPCRAFT_DB_URL");
        if (!jdbc.startsWith("jdbc:mysql://") || JDBC_CREDENTIALS.matcher(jdbc).find()) {
            throw new IllegalStateException("TRIPCRAFT_DB_URL must be a MySQL JDBC URL with separate credentials");
        }
        if (present(environment, "TRIPCRAFT_MIGRATION_USERNAME") != present(environment, "TRIPCRAFT_MIGRATION_PASSWORD")) {
            throw new IllegalStateException("Set both TRIPCRAFT_MIGRATION_USERNAME and TRIPCRAFT_MIGRATION_PASSWORD together");
        }
        URI origin;
        try {
            origin = URI.create(environment.getProperty("tripcraft.public-url", ""));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalStateException("TRIPCRAFT_PUBLIC_URL must be an HTTPS origin");
        }
        if (!"https".equalsIgnoreCase(origin.getScheme()) || origin.getHost() == null || origin.getUserInfo() != null
                || origin.getQuery() != null || origin.getFragment() != null
                || !(origin.getPath().isEmpty() || "/".equals(origin.getPath()))) {
            throw new IllegalStateException("TRIPCRAFT_PUBLIC_URL must be an HTTPS origin");
        }
        if (!environment.getProperty("server.servlet.session.cookie.secure", Boolean.class, false)) {
            throw new IllegalStateException("Production requires secure session cookies");
        }
    }

    private static boolean present(Environment environment, String key) {
        return !environment.getProperty(key, "").isBlank();
    }
}
