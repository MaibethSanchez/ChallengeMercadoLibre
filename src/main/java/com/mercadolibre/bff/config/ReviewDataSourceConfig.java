package com.mercadolibre.bff.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;

@Configuration
@EnableJpaRepositories(
        basePackages = "com.mercadolibre.bff.domain.review.repository",
        entityManagerFactoryRef = "reviewEntityManagerFactory",
        transactionManagerRef = "reviewTransactionManager"
)
public class ReviewDataSourceConfig extends DataSourceConfigSupport {

    @Value("${spring.datasource.reviews.url}")
    private String jdbcUrl;

    @Bean(name = "reviewDataSource")
    public DataSource reviewDataSource() {
        final DataSource ds = buildDataSource(jdbcUrl);
        runSchemaScript(ds, "db/reviews-schema.sql");
        runWalPragmas(ds, "reviews.db");
        return ds;
    }

    @Bean(name = "reviewEntityManagerFactory")
    public LocalContainerEntityManagerFactoryBean reviewEntityManagerFactory() {
        return buildEntityManagerFactory(
                reviewDataSource(),
                "reviewsPU",
                "com.mercadolibre.bff.domain.review.entity"
        );
    }

    @Bean(name = "reviewTransactionManager")
    public PlatformTransactionManager reviewTransactionManager() {
        final JpaTransactionManager tm = new JpaTransactionManager();
        tm.setEntityManagerFactory(reviewEntityManagerFactory().getObject());
        return tm;
    }
}
