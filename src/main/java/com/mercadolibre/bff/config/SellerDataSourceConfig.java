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
        basePackages = "com.mercadolibre.bff.domain.seller.repository",
        entityManagerFactoryRef = "sellerEntityManagerFactory",
        transactionManagerRef = "sellerTransactionManager"
)
public class SellerDataSourceConfig extends DataSourceConfigSupport {

    @Value("${spring.datasource.sellers.url}")
    private String jdbcUrl;

    @Bean(name = "sellerDataSource")
    public DataSource sellerDataSource() {
        final DataSource ds = buildDataSource(jdbcUrl);
        runSchemaScript(ds, "db/sellers-schema.sql");
        runWalPragmas(ds, "sellers.db");
        return ds;
    }

    @Bean(name = "sellerEntityManagerFactory")
    public LocalContainerEntityManagerFactoryBean sellerEntityManagerFactory() {
        return buildEntityManagerFactory(
                sellerDataSource(),
                "sellersPU",
                "com.mercadolibre.bff.domain.seller.entity"
        );
    }

    @Bean(name = "sellerTransactionManager")
    public PlatformTransactionManager sellerTransactionManager() {
        final JpaTransactionManager tm = new JpaTransactionManager();
        tm.setEntityManagerFactory(sellerEntityManagerFactory().getObject());
        return tm;
    }
}
