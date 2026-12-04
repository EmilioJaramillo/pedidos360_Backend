package com.duoc.suspel.procesador.streaming.evento;

/** Payload que nunca podra procesarse (campos faltantes o incoherentes): va directo a la DLT, sin reintentos. */
public class EventoInvalidoException extends IllegalArgumentException {

	public EventoInvalidoException(String mensaje) {
		super(mensaje);
	}
}
