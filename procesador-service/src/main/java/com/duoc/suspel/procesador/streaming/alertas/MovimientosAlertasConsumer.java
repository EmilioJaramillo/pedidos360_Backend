package com.duoc.suspel.procesador.streaming.alertas;

import com.duoc.suspel.procesador.streaming.evento.EventoInvalidoException;
import com.duoc.suspel.procesador.streaming.evento.MovimientoInventarioEvento;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Consumidor del grupo procesador-alertas: mismo topico que metricas, responsabilidad distinta. */
@Component
public class MovimientosAlertasConsumer {

	private final AlertaInventarioService service;

	public MovimientosAlertasConsumer(AlertaInventarioService service) {
		this.service = service;
	}

	@KafkaListener(id = "alertas", groupId = "${suspel.kafka.grupos.alertas}",
			topics = "${suspel.kafka.topics.movimientos}",
			properties = "spring.json.value.default.type=com.duoc.suspel.procesador.streaming.evento.MovimientoInventarioEvento")
	public void consumir(ConsumerRecord<String, MovimientoInventarioEvento> registro) {
		if (registro.value() == null) {
			throw new EventoInvalidoException("movimiento sin contenido (clave=" + registro.key() + ")");
		}
		service.procesar(registro.value());
	}
}
