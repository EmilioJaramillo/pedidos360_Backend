package com.duoc.suspel.messaging.producer;

import com.duoc.suspel.config.UsuarioActual;
import com.duoc.suspel.config.kafka.KafkaTopicsProperties;
import com.duoc.suspel.entity.ProductoSuspel;
import com.duoc.suspel.model.EstadoStockEvento;
import com.duoc.suspel.model.MovimientoInventarioEvento;
import com.duoc.suspel.model.TipoMovimiento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Productor Kafka. Envia de forma asincrona: la operacion de inventario ya quedo guardada y un fallo de
 * Kafka se registra en el log sin revertirla ni afectar la publicacion en RabbitMQ.
 */
@Component
public class KafkaStreamingPublisher implements StreamingEventPublisher {

	private static final Logger log = LoggerFactory.getLogger(KafkaStreamingPublisher.class);

	private final KafkaTemplate<String, Object> kafkaTemplate;
	private final KafkaTopicsProperties props;
	private final int umbralStockBajo;

	public KafkaStreamingPublisher(KafkaTemplate<String, Object> kafkaTemplate, KafkaTopicsProperties props,
			@Value("${suspel.inventario.umbral-stock-bajo}") int umbralStockBajo) {
		this.kafkaTemplate = kafkaTemplate;
		this.props = props;
		this.umbralStockBajo = umbralStockBajo;
	}

	@Override
	public void publicarMovimiento(TipoMovimiento tipo, ProductoSuspel producto, Integer cantidadAnterior) {
		String usuario = UsuarioActual.nombre();
		// La clave define la particion: los eventos de un mismo producto conservan su orden.
		String clave = String.valueOf(producto.getId());

		enviar(props.topics().movimientos(), clave,
				MovimientoInventarioEvento.de(tipo, producto, cantidadAnterior, usuario), tipo.name());

		// Topico compactado: un tombstone (valor null) borra el producto del estado al compactar.
		Object estado = tipo == TipoMovimiento.ELIMINACION ? null
				: EstadoStockEvento.de(producto, umbralStockBajo, usuario);
		enviar(props.topics().estado(), clave, estado, estado == null ? "TOMBSTONE" : "ESTADO");
	}

	private void enviar(String topico, String clave, Object valor, String descripcion) {
		try {
			kafkaTemplate.send(topico, clave, valor).whenComplete((resultado, error) -> {
				if (error != null) {
					log.error("Kafka: no se pudo publicar {} en {} clave={}: {}", descripcion, topico, clave,
							error.getMessage());
					return;
				}
				log.info("Kafka: {} publicado en {} particion={} offset={} clave={}", descripcion, topico,
						resultado.getRecordMetadata().partition(), resultado.getRecordMetadata().offset(), clave);
			});
		}
		catch (KafkaException | IllegalStateException ex) {
			// p. ej. metadata no disponible antes de max.block.ms
			log.error("Kafka: no se pudo enviar {} a {} clave={}: {}", descripcion, topico, clave, ex.getMessage());
		}
	}
}
