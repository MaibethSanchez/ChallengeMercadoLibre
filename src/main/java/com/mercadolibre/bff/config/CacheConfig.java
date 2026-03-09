package com.mercadolibre.bff.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration
public class CacheConfig {

    private static final int ITEM_DETAIL_TTL_SECONDS = 300;
    private static final int ITEM_REVIEWS_TTL_SECONDS = 120;
    private static final long MAX_CACHE_SIZE = 1000L;

    @Bean
    public CacheManager cacheManager() {
        final CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.registerCustomCache("item-detail",
                Caffeine.newBuilder()
                        .expireAfterWrite(ITEM_DETAIL_TTL_SECONDS, TimeUnit.SECONDS)
                        .maximumSize(MAX_CACHE_SIZE)
                        .build());
        manager.registerCustomCache("item-reviews",
                Caffeine.newBuilder()
                        .expireAfterWrite(ITEM_REVIEWS_TTL_SECONDS, TimeUnit.SECONDS)
                        .maximumSize(MAX_CACHE_SIZE)
                        .build());
        return manager;
    }
}
