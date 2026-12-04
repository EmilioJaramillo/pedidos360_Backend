package com.duoc.suspel.kafkaadmin.exception;

/** Reglas de negocio que dependen del cluster (brokers disponibles, particiones actuales, configs). */
public class SolicitudInvalidaException extends RuntimeException {

	public SolicitudInvalidaException(String mensaje) {
		super(mensaje);
	}
}
