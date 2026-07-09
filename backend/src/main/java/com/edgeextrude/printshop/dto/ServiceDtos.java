package com.edgeextrude.printshop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public class ServiceDtos {

    public record ServiceRequest(
            @NotBlank String name,
            String description,
            @NotBlank String material,
            @NotNull @PositiveOrZero BigDecimal pricePerGram,
            @NotNull @PositiveOrZero BigDecimal baseFee,
            boolean active) {
    }

    public record ServiceResponse(
            Long id, String name, String description, String material,
            BigDecimal pricePerGram, BigDecimal baseFee, boolean active) {
    }
}
