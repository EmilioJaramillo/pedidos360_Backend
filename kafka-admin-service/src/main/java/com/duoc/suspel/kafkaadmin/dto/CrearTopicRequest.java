package com.duoc.suspel.kafkaadmin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record CrearTopicRequest(
		@NotBlank(message = "es obligatorio")
		@Pattern(regexp = ReglasValidacion.TOPICO, message = ReglasValidacion.TOPICO_MENSAJE) String nombre,
		@NotNull(message = "es obligatorio") @Min(value = 1, message = "minimo 1")
		@Max(value = 12, message = "maximo 12") Integer particiones,
		@NotNull(message = "es obligatorio") @Min(value = 1, message = "minimo 1")
		@Max(value = 3, message = "maximo 3 (el cluster tiene 3 brokers)") Integer replicas,
		@NotNull(message = "es obligatorio")
		@Min(value = ReglasValidacion.RETENCION_MINIMA_MS, message = "minimo 60000 ms") Long retentionMs,
		@NotBlank(message = "es obligatorio")
		@Pattern(regexp = ReglasValidacion.CLEANUP_POLICY, message = ReglasValidacion.CLEANUP_POLICY_MENSAJE) String cleanupPolicy) {
}
