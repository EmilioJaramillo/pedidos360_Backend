package com.duoc.suspel.messaging.producer;

import com.duoc.suspel.entity.ProductoSuspel;
import com.duoc.suspel.model.TipoMovimiento;

/** Publica el stream de inventario (Kafka). Es independiente de la mensajeria operacional (RabbitMQ). */
public interface StreamingEventPublisher {

	/** Publica un movimiento en el historial y el nuevo estado del producto (tombstone si se elimino). */
	void publicarMovimiento(TipoMovimiento tipo, ProductoSuspel producto, Integer cantidadAnterior);
}
