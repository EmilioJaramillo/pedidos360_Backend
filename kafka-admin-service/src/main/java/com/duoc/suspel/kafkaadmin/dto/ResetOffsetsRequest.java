package com.duoc.suspel.kafkaadmin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Reubica los offsets del grupo en un topico: earliest reprocesa todo, latest salta lo pendiente. */
public record ResetOffsetsRequest(
		@NotBlank(message = "es obligatorio")
		@Pattern(regexp = ReglasValidacion.TOPICO, message = ReglasValidacion.TOPICO_MENSAJE) String topico,
		@NotBlank(message = "es obligatorio")
		@Pattern(regexp = "^(earliest|latest)$", message = "debe ser earliest o latest") String estrategia) {
}
