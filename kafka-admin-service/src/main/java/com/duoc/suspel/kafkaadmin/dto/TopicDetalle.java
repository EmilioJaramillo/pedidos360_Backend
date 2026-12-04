package com.duoc.suspel.kafkaadmin.dto;

import java.util.List;
import java.util.Map;

public record TopicDetalle(String nombre, int particiones, int replicationFactor, boolean protegido,
		Map<String, String> configs, List<ParticionDetalle> detalleParticiones) {

	/** Leader -1 = particion sin lider; enSincronia false = alguna replica fuera del ISR. */
	public record ParticionDetalle(int particion, int leader, List<Integer> replicas, List<Integer> isr,
			boolean enSincronia, long offsetFinal) {
	}
}
