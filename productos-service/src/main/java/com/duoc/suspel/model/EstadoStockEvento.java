package com.duoc.suspel.model;

import com.duoc.suspel.entity.ProductoSuspel;
import java.time.Instant;

/**
 * Valor del topico compactado suspel.inventario.estado (clave = productoId). Kafka conserva solo el
 * ultimo estado de cada producto; una eliminacion se publica como tombstone (valor null).
 *
 * @param productoId      clave de compactacion
 * @param nombre          nombre de la sustancia
 * @param imo             clase IMO
 * @param bodega          bodega donde esta almacenada
 * @param cantidad        stock actual
 * @param umbralStockBajo umbral vigente al publicar: el consumidor no necesita conocer la regla de negocio
 * @param stockBajo       cantidad menor a umbralStockBajo
 * @param actualizadoPor  usuario que hizo el ultimo cambio
 * @param fecha           instante del ultimo cambio
 * @param version         version del esquema
 */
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

	public static EstadoStockEvento de(ProductoSuspel producto, int umbralStockBajo, String usuario) {
		int cantidad = producto.getCantidad() == null ? 0 : producto.getCantidad();
		return new EstadoStockEvento(producto.getId(), producto.getNombre(), producto.getImo(), producto.getBodega(),
				cantidad, umbralStockBajo, cantidad < umbralStockBajo, usuario, Instant.now(),
				MovimientoInventarioEvento.VERSION_ACTUAL);
	}
}
