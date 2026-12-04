package com.duoc.suspel.kafkaadmin.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.Map;

/** Configuraciones a modificar, por ejemplo {"configs": {"retention.ms": "86400000", "segment.ms": "3600000"}}. */
public record ConfigTopicRequest(@NotEmpty(message = "debe incluir al menos una configuracion") Map<String, String> configs) {
}
