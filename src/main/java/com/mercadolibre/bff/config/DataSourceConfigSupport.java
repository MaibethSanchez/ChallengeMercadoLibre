package com.mercadolibre.bff.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.hibernate.community.dialect.SQLiteDialect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.DatabasePopulatorUtils;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;

/**
 * Shared configuration logic for all five domain DataSources.
 * Each subclass supplies its JDBC URL, entity package, and SQL script path.
 */
abstract class DataSourceConfigSupport {

    private static final Logger log = LoggerFactory.getLogger(DataSourceConfigSupport.class);

    @Value("${spring.jpa.hibernate.ddl-auto:validate}")
    private String ddlAuto;

    protected HikariDataSource buildDataSource(final String jdbcUrl) {
        final HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl(jdbcUrl);
        cfg.setDriverClassName("org.sqlite.JDBC");
        cfg.setMaximumPoolSize(5);
        cfg.setConnectionTimeout(30_000);
        return new HikariDataSource(cfg);
    }

    protected void runWalPragmas(final DataSource dataSource, final String dbName) {
        final JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        final String mode = jdbc.queryForObject("PRAGMA journal_mode=WAL", String.class);
        jdbc.execute("PRAGMA synchronous=NORMAL");
        jdbc.execute("PRAGMA cache_size=10000");
        log.info("[{}] journal_mode={}", dbName, mode);
    }

    protected void runSchemaScript(final DataSource dataSource, final String scriptPath) {
        final ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        populator.addScript(new ClassPathResource(scriptPath));
        populator.setSeparator(";");
        populator.setIgnoreFailedDrops(true);
        // Execute PRAGMAs in the script as well so every connection gets WAL
        populator.setContinueOnError(true);
        DatabasePopulatorUtils.execute(populator, dataSource);
    }

    protected LocalContainerEntityManagerFactoryBean buildEntityManagerFactory(
            final DataSource dataSource,
            final String persistenceUnitName,
            final String entityPackage) {

        final HibernateJpaVendorAdapter adapter = new HibernateJpaVendorAdapter();
        adapter.setGenerateDdl(false);

        final Map<String, Object> props = new HashMap<>();
        props.put("hibernate.dialect", SQLiteDialect.class.getName());
        props.put("hibernate.hbm2ddl.auto", ddlAuto);
        props.put("hibernate.show_sql", false);
        props.put("hibernate.default_batch_fetch_size", 20);

        final LocalContainerEntityManagerFactoryBean factory =
                new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(dataSource);
        factory.setJpaVendorAdapter(adapter);
        factory.setPackagesToScan(entityPackage);
        factory.setPersistenceUnitName(persistenceUnitName);
        factory.setJpaPropertyMap(props);
        return factory;
    }
}
