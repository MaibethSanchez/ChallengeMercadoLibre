package com.mercadolibre.bff.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;

@Configuration
@EnableJpaRepositories(
        basePackages = "com.mercadolibre.bff.domain.product.repository",
        entityManagerFactoryRef = "productEntityManagerFactory",
        transactionManagerRef = "productTransactionManager"
)
public class ProductDataSourceConfig extends DataSourceConfigSupport {

    @Value("${spring.datasource.products.url}")
    private String jdbcUrl;

    @Primary
    @Bean(name = "productDataSource")
    public DataSource productDataSource() {
        final DataSource ds = buildDataSource(jdbcUrl);
        runSchemaScript(ds, "db/products-schema.sql");
        runWalPragmas(ds, "products.db");
        return ds;
    }

    @Primary
    @Bean(name = "productEntityManagerFactory")
    public LocalContainerEntityManagerFactoryBean productEntityManagerFactory() {
        return buildEntityManagerFactory(
                productDataSource(),
                "productsPU",
                "com.mercadolibre.bff.domain.product.entity"
        );
    }

    @Primary
    @Bean(name = "productTransactionManager")
    public PlatformTransactionManager productTransactionManager() {
        final JpaTransactionManager tm = new JpaTransactionManager();
        tm.setEntityManagerFactory(productEntityManagerFactory().getObject());
        return tm;
    }
}
