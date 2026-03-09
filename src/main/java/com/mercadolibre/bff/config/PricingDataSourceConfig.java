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
        basePackages = "com.mercadolibre.bff.domain.pricing.repository",
        entityManagerFactoryRef = "pricingEntityManagerFactory",
        transactionManagerRef = "pricingTransactionManager"
)
public class PricingDataSourceConfig extends DataSourceConfigSupport {

    @Value("${spring.datasource.pricing.url}")
    private String jdbcUrl;

    @Bean(name = "pricingDataSource")
    public DataSource pricingDataSource() {
        final DataSource ds = buildDataSource(jdbcUrl);
        runSchemaScript(ds, "db/pricing-schema.sql");
        runWalPragmas(ds, "pricing.db");
        return ds;
    }

    @Bean(name = "pricingEntityManagerFactory")
    public LocalContainerEntityManagerFactoryBean pricingEntityManagerFactory() {
        return buildEntityManagerFactory(
                pricingDataSource(),
                "pricingPU",
                "com.mercadolibre.bff.domain.pricing.entity"
        );
    }

    @Bean(name = "pricingTransactionManager")
    public PlatformTransactionManager pricingTransactionManager() {
        final JpaTransactionManager tm = new JpaTransactionManager();
        tm.setEntityManagerFactory(pricingEntityManagerFactory().getObject());
        return tm;
    }
}
