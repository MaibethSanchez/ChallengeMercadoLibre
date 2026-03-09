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
        basePackages = "com.mercadolibre.bff.domain.shipping.repository",
        entityManagerFactoryRef = "shippingEntityManagerFactory",
        transactionManagerRef = "shippingTransactionManager"
)
public class ShippingDataSourceConfig extends DataSourceConfigSupport {

    @Value("${spring.datasource.shipping.url}")
    private String jdbcUrl;

    @Bean(name = "shippingDataSource")
    public DataSource shippingDataSource() {
        final DataSource ds = buildDataSource(jdbcUrl);
        runSchemaScript(ds, "db/shipping-schema.sql");
        runWalPragmas(ds, "shipping.db");
        return ds;
    }

    @Bean(name = "shippingEntityManagerFactory")
    public LocalContainerEntityManagerFactoryBean shippingEntityManagerFactory() {
        return buildEntityManagerFactory(
                shippingDataSource(),
                "shippingPU",
                "com.mercadolibre.bff.domain.shipping.entity"
        );
    }

    @Bean(name = "shippingTransactionManager")
    public PlatformTransactionManager shippingTransactionManager() {
        final JpaTransactionManager tm = new JpaTransactionManager();
        tm.setEntityManagerFactory(shippingEntityManagerFactory().getObject());
        return tm;
    }
}
