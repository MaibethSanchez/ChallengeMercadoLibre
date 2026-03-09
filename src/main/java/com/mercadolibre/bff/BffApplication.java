package com.mercadolibre.bff;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

// Exclude auto-configuration: five manual DataSource beans are defined in config/ — Spring Boot's
// auto-config would conflict by attempting to create a single default DataSource.
@SpringBootApplication(exclude = {
        DataSourceAutoConfiguration.class,
        HibernateJpaAutoConfiguration.class
})
@EnableCaching      // activates @Cacheable / @CacheEvict
@EnableRetry        // activates @Retryable on domain service calls
@EnableMethodSecurity(prePostEnabled = true) // activates @PreAuthorize on controller methods
public class BffApplication {

    public static void main(final String[] args) {
        SpringApplication.run(BffApplication.class, args);
    }
}
