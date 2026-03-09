package com.mercadolibre.bff.application.aggregator;

import java.util.List;

/**
 * Wraps a response that may be partial: non-critical domain failures produce null fields
 * and a warning entry rather than a full 500 error.
 */
public record PartialResponse<T>(T data, List<String> warnings) {}
