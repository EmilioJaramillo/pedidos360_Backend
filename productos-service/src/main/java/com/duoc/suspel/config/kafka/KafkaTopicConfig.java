package com.duoc.suspel.config.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Declaracion de los topicos que produce este servicio. Spring los crea al iniciar si no existen; el script
 * kafka/crear-y-verificar-topics.sh aplica la misma configuracion sobre topicos ya existentes (NewTopic no
 * altera la configuracion de un topico preexistente).
 */
@Configuration
@EnableConfigurationProperties(KafkaTopicsProperties.class)
public class KafkaTopicConfig {

	private static final String SIETE_DIAS_MS = "604800000";
	private static final String TREINTA_DIAS_MS = "2592000000";

	private final KafkaTopicsProperties props;

	public KafkaTopicConfig(KafkaTopicsProperties props) {
		this.props = props;
	}

	/** Historial de movimientos: 7 dias de retencion para analitica y reproceso. */
	@Bean
	public NewTopic movimientosTopic() {
		return TopicBuilder.name(props.topics().movimientos())
				.partitions(props.particiones()).replicas(props.replicas())
				.config("cleanup.policy", "delete")
				.config("retention.ms", SIETE_DIAS_MS)
				.config("min.insync.replicas", "2")
				.config("segment.ms", "86400000")
				.build();
	}

	/** Estado actual por producto: compactado, Kafka conserva el ultimo valor de cada clave (productoId). */
	@Bean
	public NewTopic estadoTopic() {
		return TopicBuilder.name(props.topics().estado())
				.partitions(props.particiones()).replicas(props.replicas())
				.compact()
				.config("min.insync.replicas", "2")
				.config("min.cleanable.dirty.ratio", "0.1")
				.config("segment.ms", "3600000")
				.config("delete.retention.ms", "86400000")
				.build();
	}

	@Bean
	public NewTopic movimientosDltTopic() {
		return dlt(props.topics().movimientos());
	}

	@Bean
	public NewTopic estadoDltTopic() {
		return dlt(props.topics().estado());
	}

	/** La DLT tiene las mismas particiones que su topico: el recuperador publica en la particion de origen. */
	private NewTopic dlt(String topico) {
		return TopicBuilder.name(topico + ".DLT")
				.partitions(props.particiones()).replicas(props.replicas())
				.config("cleanup.policy", "delete")
				.config("retention.ms", TREINTA_DIAS_MS)
				.config("min.insync.replicas", "2")
				.build();
	}
}
