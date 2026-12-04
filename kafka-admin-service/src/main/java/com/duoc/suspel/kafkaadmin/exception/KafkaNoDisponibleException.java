package com.duoc.suspel.kafkaadmin.exception;

public class KafkaNoDisponibleException extends RuntimeException {

	public KafkaNoDisponibleException(String mensaje, Throwable causa) {
		super(mensaje, causa);
	}
}
