package com.duoc.suspel.kafkaadmin.dto;

/** Vista de lista: particionesSubReplicadas &gt; 0 indica un broker caido o atrasado. */
public record TopicResumen(String nombre, int particiones, int replicationFactor, boolean protegido,
		long particionesSubReplicadas) {
}
