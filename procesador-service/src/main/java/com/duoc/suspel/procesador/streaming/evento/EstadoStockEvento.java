package com.duoc.suspel.procesador.streaming.evento;

import java.time.Instant;

/** DTO del topico compactado suspel.inventario.estado (clave = productoId; valor null = producto eliminado). */
public record EstadoStockEvento(
		Long productoId,
		String nombre,
		String imo,
		String bodega,
		Integer cantidad,
		Integer umbralStockBajo,
		boolean stockBajo,
		String actualizadoPor,
		Instant fecha,
		int version) {

	public void validar(String clave) {
		if (productoId == null || fecha == null || bodega == null || bodega.isBlank()) {
			throw new EventoInvalidoException("productoId, bodega y fecha son obligatorios (clave=" + clave + ")");
		}
		if (!String.valueOf(productoId).equals(clave)) {
			throw new EventoInvalidoException("la clave " + clave + " no coincide con productoId " + productoId);
		}
		if (cantidad == null || cantidad < 0) {
			throw new EventoInvalidoException("cantidad invalida: " + cantidad + " (clave=" + clave + ")");
		}
	}
}
