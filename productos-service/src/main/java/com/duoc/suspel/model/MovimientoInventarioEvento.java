package com.duoc.suspel.model;

import com.duoc.suspel.entity.ProductoSuspel;
import java.time.Instant;
import java.util.UUID;

/**
 * Evento del topico suspel.inventario.movimientos (clave = productoId).
 *
 * @param eventoId         identificador unico: permite al consumidor descartar duplicados (idempotencia)
 * @param tipo             creacion, actualizacion o eliminacion
 * @param productoId       clave del mensaje: todos los movimientos de un producto quedan en la misma particion, en orden
 * @param nombre           nombre de la sustancia
 * @param imo              clase IMO, para analizar riesgo por tipo de sustancia
 * @param bodega           bodega afectada, para metricas por bodega
 * @param cantidadAnterior stock antes del movimiento (null en una creacion)
 * @param cantidadNueva    stock despues del movimiento (0 en una eliminacion)
 * @param variacion        cantidadNueva - cantidadAnterior: el consumidor detecta caidas bruscas sin consultar la BD
 * @param usuario          usuario de Cognito que hizo el cambio (auditoria)
 * @param fecha            instante del movimiento
 * @param version          version del esquema del evento, para evolucionarlo sin romper consumidores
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

	public static final int VERSION_ACTUAL = 1;

	public static MovimientoInventarioEvento de(TipoMovimiento tipo, ProductoSuspel producto, Integer cantidadAnterior,
			String usuario) {
		int nueva = tipo == TipoMovimiento.ELIMINACION || producto.getCantidad() == null ? 0 : producto.getCantidad();
		int anterior = cantidadAnterior == null ? 0 : cantidadAnterior;
		return new MovimientoInventarioEvento(UUID.randomUUID().toString(), tipo, producto.getId(), producto.getNombre(),
				producto.getImo(), producto.getBodega(), cantidadAnterior, nueva, nueva - anterior, usuario, Instant.now(),
				VERSION_ACTUAL);
	}
}
