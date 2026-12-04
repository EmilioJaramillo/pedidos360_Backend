package com.duoc.suspel.procesador.streaming.evento;

import java.time.Instant;

/**
 * DTO del topico suspel.inventario.movimientos. Es una copia del contrato publicado por productos-service:
 * cada servicio tiene su propio DTO y solo comparten el formato JSON.
 */
public record MovimientoInventarioEvento(
		String eventoId,
		TipoMovimiento tipo,
		Long productoId,
		String nombre,
		String imo,
		String bodega,
		Integer cantidadAnterior,
		Integer cantidadNueva,
		Integer variacion,
		String usuario,
		Instant fecha,
		int version) {

	public static final int VERSION_SOPORTADA = 1;

	/** Valida el payload antes de procesarlo; lanza EventoInvalidoException (no recuperable). */
	public void validar() {
		if (eventoId == null || eventoId.isBlank()) {
			throw new EventoInvalidoException("eventoId es obligatorio");
		}
		if (tipo == null || productoId == null || fecha == null) {
			throw new EventoInvalidoException("tipo, productoId y fecha son obligatorios (eventoId=" + eventoId + ")");
		}
		if (bodega == null || bodega.isBlank()) {
			throw new EventoInvalidoException("bodega es obligatoria (eventoId=" + eventoId + ")");
		}
		if (cantidadNueva == null || cantidadNueva < 0) {
			throw new EventoInvalidoException("cantidadNueva invalida: " + cantidadNueva + " (eventoId=" + eventoId + ")");
		}
		if (version > VERSION_SOPORTADA) {
			throw new EventoInvalidoException("version de esquema no soportada: " + version);
		}
	}
}
