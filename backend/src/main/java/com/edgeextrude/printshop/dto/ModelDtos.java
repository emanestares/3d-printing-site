package com.edgeextrude.printshop.dto;

import java.time.Instant;

public class ModelDtos {

    public record ModelResponse(
            Long id, String name, String fileFormat, Double estimatedWeightGrams, Instant uploadedAt) {
    }

    public record ViewUrlResponse(String url, String fileFormat) {
    }
}
