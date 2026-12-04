package com.duoc.suspel.config.kafka;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Nombres y dimensionamiento de los topicos Kafka (suspel.kafka en application.yml). */
@ConfigurationProperties(prefix = "suspel.kafka")
public record KafkaTopicsProperties(Topics topics, int particiones, int replicas) {

	public record Topics(String movimientos, String estado) {
	}
}
