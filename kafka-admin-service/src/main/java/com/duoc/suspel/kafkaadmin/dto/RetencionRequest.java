package com.duoc.suspel.kafkaadmin.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record RetencionRequest(
		@NotNull(message = "es obligatorio")
		@Min(value = ReglasValidacion.RETENCION_MINIMA_MS, message = "minimo 60000 ms") Long retentionMs) {
}
