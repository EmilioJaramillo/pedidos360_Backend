package com.duoc.suspel.procesador.config.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.Serializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.DelegatingByTypeSerializer;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Manejo de errores de todos los @KafkaListener del servicio:
 * <ul>
 * <li>Error transitorio (canal de alertas caido, BD no disponible): 3 reintentos separados por 1 segundo.</li>
 * <li>Payload invalido (IllegalArgumentException / EventoInvalidoException) o JSON mal formado: no se corrigen
 * repitiendo el procesamiento, van directo a la DLT.</li>
 * <li>Agotados los reintentos, el registro se publica en &lt;topico&gt;.DLT, en la misma particion, con headers
 * que indican la excepcion, el topico, la particion y el offset de origen.</li>
 * </ul>
 * Asi un mensaje defectuoso nunca bloquea la particion ni detiene al consumidor.
 */
@Configuration
public class KafkaErrorConfig {

	private static final Logger log = LoggerFactory.getLogger(KafkaErrorConfig.class);

	/**
	 * Productor exclusivo para la DLT: reenvia el valor como JSON o, si no se pudo deserializar, los bytes
	 * originales tal como llegaron.
	 */
	@Bean
	public KafkaTemplate<String, Object> dltKafkaTemplate(
			@Value("${spring.kafka.bootstrap-servers}") String bootstrapServers) {
		Map<String, Object> props = Map.of(
				ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
				ProducerConfig.CLIENT_ID_CONFIG, "procesador-service-dlt",
				ProducerConfig.ACKS_CONFIG, "all",
				ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true,
				ProducerConfig.MAX_BLOCK_MS_CONFIG, 5000);
		Map<Class<?>, Serializer<?>> serializers = new LinkedHashMap<>();
		serializers.put(byte[].class, new ByteArraySerializer());
		serializers.put(Object.class, new JsonSerializer<>().noTypeInfo());
		DefaultKafkaProducerFactory<String, Object> factory = new DefaultKafkaProducerFactory<>(props,
				new StringSerializer(), new DelegatingByTypeSerializer(serializers, true));
		return new KafkaTemplate<>(factory);
	}

	@Bean
	public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, Object> dltKafkaTemplate,
			@Value("${suspel.kafka.dlt-sufijo}") String sufijoDlt,
			@Value("${suspel.kafka.reintentos}") long reintentos,
			@Value("${suspel.kafka.espera-reintento-ms}") long esperaMs) {

		DeadLetterPublishingRecoverer dlt = new DeadLetterPublishingRecoverer(dltKafkaTemplate,
				(registro, ex) -> new TopicPartition(registro.topic() + sufijoDlt, registro.partition()));

		DefaultErrorHandler handler = new DefaultErrorHandler((registro, ex) -> {
			log.error("Kafka DLT: topico={} particion={} offset={} clave={} destino={} motivo={}", registro.topic(),
					registro.partition(), registro.offset(), registro.key(), registro.topic() + sufijoDlt,
					causa(ex).getMessage());
			dlt.accept(registro, ex);
		}, new FixedBackOff(esperaMs, reintentos));

		// DeserializationException y errores de conversion ya son no reintentables por defecto.
		handler.addNotRetryableExceptions(JsonProcessingException.class, IllegalArgumentException.class);
		// intento cuenta la entrega original (1) mas los reintentos: total = reintentos + 1
		handler.setRetryListeners((ConsumerRecord<?, ?> registro, Exception ex, int intento) -> log.warn(
				"Kafka intento {}/{} fallido: topico={} particion={} offset={} clave={} motivo={}", intento,
				reintentos + 1, registro.topic(), registro.partition(), registro.offset(), registro.key(),
				causa(ex).getMessage()));
		return handler;
	}

	private static Throwable causa(Throwable ex) {
		Throwable actual = ex;
		while (actual.getCause() != null && actual.getCause() != actual) {
			actual = actual.getCause();
		}
		return actual;
	}
}
