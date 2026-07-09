package com.edgeextrude.printshop.dto;

import com.edgeextrude.printshop.model.OrderStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;

public class OrderDtos {

    public record OrderRequest(
            @NotNull Long modelId,
            @NotNull Long serviceId,
            @Min(1) int quantity,
            @NotNull @Positive Double estimatedWeightGrams,
            String notes) {
    }

    public record OrderResponse(
            Long id,
            Long modelId,
            String modelName,
            Long serviceId,
            String serviceName,
            int quantity,
            OrderStatus status,
            BigDecimal quotedPrice,
            String notes,
            Instant createdAt) {
    }

    public record StatusUpdateRequest(@NotNull OrderStatus status) {
    }
}
