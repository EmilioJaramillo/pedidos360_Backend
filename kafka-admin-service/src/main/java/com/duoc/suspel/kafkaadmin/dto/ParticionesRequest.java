package com.duoc.suspel.kafkaadmin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Kafka solo permite aumentar particiones: total debe ser mayor al actual. */
public record ParticionesRequest(
		@NotNull(message = "es obligatorio") @Min(value = 2, message = "minimo 2")
		@Max(value = 24, message = "maximo 24") Integer total) {
}
