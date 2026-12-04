package com.duoc.suspel.procesador.streaming.metricas;

import com.duoc.suspel.procesador.streaming.evento.MovimientoInventarioEvento;
import com.duoc.suspel.procesador.streaming.evento.EventoInvalidoException;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumidor del grupo procesador-metricas (topico de movimientos). Solo adapta el registro Kafka y delega en
 * el servicio de dominio; reintentos y DLT los resuelve el error handler comun.
 */
@Component
public class MovimientosMetricasConsumer {

	private final MetricasInventarioService service;

	public MovimientosMetricasConsumer(MetricasInventarioService service) {
		this.service = service;
	}

	@KafkaListener(id = "metricas", groupId = "${suspel.kafka.grupos.metricas}",
			topics = "${suspel.kafka.topics.movimientos}",
			properties = "spring.json.value.default.type=com.duoc.suspel.procesador.streaming.evento.MovimientoInventarioEvento")
	public void consumir(ConsumerRecord<String, MovimientoInventarioEvento> registro) {
		if (registro.value() == null) {
			throw new EventoInvalidoException("movimiento sin contenido (clave=" + registro.key() + ")");
		}
		service.registrar(registro.value(), registro.partition(), registro.offset());
	}
}
