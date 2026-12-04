package com.duoc.suspel.kafkaadmin.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Reglas de administracion: timeout del AdminClient, topicos protegidos y configuraciones editables. */
@ConfigurationProperties(prefix = "suspel.kafka-admin")
public record KafkaAdminProperties(long timeoutMs, List<String> prefijosProtegidos, List<String> configsEditables) {

	public boolean esProtegido(String topico) {
		return prefijosProtegidos.stream().anyMatch(topico::startsWith);
	}
}
