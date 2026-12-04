package com.duoc.suspel.procesador.streaming.estado;

import com.duoc.suspel.procesador.streaming.evento.EstadoStockEvento;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.listener.ConsumerSeekAware;
import org.springframework.stereotype.Component;

/**
 * Consumidor del grupo procesador-estado (topico compactado). Al recibir sus particiones vuelve al inicio:
 * como Kafka conserva el ultimo estado de cada producto, releerlo reconstruye la vista completa aunque la
 * base de datos del servicio (H2 en memoria) se haya perdido al reiniciar.
 */
@Component
public class EstadoStockConsumer implements ConsumerSeekAware {

	private static final Logger log = LoggerFactory.getLogger(EstadoStockConsumer.class);

	private final EstadoStockService service;

	public EstadoStockConsumer(EstadoStockService service) {
		this.service = service;
	}

	@Override
	public void onPartitionsAssigned(Map<TopicPartition, Long> asignaciones, ConsumerSeekCallback callback) {
		log.info("Estado: reconstruyendo desde el inicio del topico compactado, particiones={}", asignaciones.keySet());
		callback.seekToBeginning(asignaciones.keySet());
	}

	@KafkaListener(id = "estado", groupId = "${suspel.kafka.grupos.estado}", topics = "${suspel.kafka.topics.estado}",
			properties = "spring.json.value.default.type=com.duoc.suspel.procesador.streaming.evento.EstadoStockEvento")
	public void consumir(ConsumerRecord<String, EstadoStockEvento> registro) {
		// valor null = tombstone (producto eliminado)
		service.aplicar(registro.key(), registro.value());
	}
}
