package com.duoc.suspel.kafkaadmin.service;

import com.duoc.suspel.kafkaadmin.config.KafkaAdminProperties;
import com.duoc.suspel.kafkaadmin.dto.ClusterResponse;
import com.duoc.suspel.kafkaadmin.dto.CrearTopicRequest;
import com.duoc.suspel.kafkaadmin.dto.GrupoDetalle;
import com.duoc.suspel.kafkaadmin.dto.GrupoResumen;
import com.duoc.suspel.kafkaadmin.dto.ResetOffsetsRequest;
import com.duoc.suspel.kafkaadmin.dto.TopicDetalle;
import com.duoc.suspel.kafkaadmin.dto.TopicResumen;
import com.duoc.suspel.kafkaadmin.exception.KafkaNoDisponibleException;
import com.duoc.suspel.kafkaadmin.exception.RecursoEnConflictoException;
import com.duoc.suspel.kafkaadmin.exception.RecursoNoEncontradoException;
import com.duoc.suspel.kafkaadmin.exception.SolicitudInvalidaException;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AlterConfigOp;
import org.apache.kafka.clients.admin.Config;
import org.apache.kafka.clients.admin.ConfigEntry;
import org.apache.kafka.clients.admin.ConsumerGroupDescription;
import org.apache.kafka.clients.admin.ConsumerGroupListing;
import org.apache.kafka.clients.admin.DescribeClusterResult;
import org.apache.kafka.clients.admin.ListOffsetsResult.ListOffsetsResultInfo;
import org.apache.kafka.clients.admin.NewPartitions;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.admin.TopicDescription;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.ConsumerGroupState;
import org.apache.kafka.common.KafkaFuture;
import org.apache.kafka.common.Node;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.TopicPartitionInfo;
import org.apache.kafka.common.config.ConfigResource;
import org.apache.kafka.common.errors.GroupIdNotFoundException;
import org.apache.kafka.common.errors.GroupNotEmptyException;
import org.apache.kafka.common.errors.InvalidConfigurationException;
import org.apache.kafka.common.errors.InvalidPartitionsException;
import org.apache.kafka.common.errors.InvalidReplicationFactorException;
import org.apache.kafka.common.errors.InvalidRequestException;
import org.apache.kafka.common.errors.InvalidTopicException;
import org.apache.kafka.common.errors.PolicyViolationException;
import org.apache.kafka.common.errors.TopicExistsException;
import org.apache.kafka.common.errors.UnknownMemberIdException;
import org.apache.kafka.common.errors.UnknownTopicOrPartitionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Administracion del cluster mediante AdminClient: topicos, configuraciones, brokers y consumer groups. Cada llamada
 * espera el KafkaFuture con timeout y traduce los errores de Kafka a excepciones HTTP del servicio.
 */
@Service
public class KafkaAdminService {

	private static final Logger log = LoggerFactory.getLogger(KafkaAdminService.class);

	/** Configuraciones mostradas en el detalle de un topico. */
	private static final List<String> CONFIGS_VISIBLES = List.of("cleanup.policy", "retention.ms", "retention.bytes",
			"min.insync.replicas", "segment.ms", "delete.retention.ms", "min.cleanable.dirty.ratio",
			"max.message.bytes");

	private final AdminClient admin;
	private final KafkaAdminProperties propiedades;

	public KafkaAdminService(AdminClient admin, KafkaAdminProperties propiedades) {
		this.admin = admin;
		this.propiedades = propiedades;
	}

	// ---------------------------------------------------------------- cluster

	public ClusterResponse describirCluster() {
		DescribeClusterResult cluster = admin.describeCluster();
		Collection<Node> nodos = esperar(cluster.nodes());
		Node controller = esperar(cluster.controller());
		List<ClusterResponse.Broker> brokers = nodos.stream().sorted(Comparator.comparingInt(Node::id))
				.map(n -> new ClusterResponse.Broker(n.id(), n.host(), n.port(), n.rack())).toList();
		return new ClusterResponse(esperar(cluster.clusterId()), controller == null ? -1 : controller.id(),
				brokers.size(), brokers);
	}

	// ---------------------------------------------------------------- topicos

	public List<TopicResumen> listarTopicos() {
		Set<String> nombres = esperar(admin.listTopics().names());
		if (nombres.isEmpty()) {
			return List.of();
		}
		return esperar(admin.describeTopics(nombres).allTopicNames()).values().stream()
				.sorted(Comparator.comparing(TopicDescription::name))
				.map(d -> new TopicResumen(d.name(), d.partitions().size(), factorReplicacion(d),
						propiedades.esProtegido(d.name()),
						d.partitions().stream().filter(p -> p.isr().size() < p.replicas().size()).count()))
				.toList();
	}

	public TopicDetalle consultarTopico(String nombre) {
		TopicDescription descripcion = describir(nombre);
		ConfigResource recurso = recurso(nombre);
		Config config = esperar(admin.describeConfigs(List.of(recurso)).values().get(recurso));
		Map<String, String> configs = new LinkedHashMap<>();
		CONFIGS_VISIBLES.forEach(clave -> {
			ConfigEntry entrada = config.get(clave);
			if (entrada != null) {
				configs.put(clave, entrada.value());
			}
		});

		Map<TopicPartition, OffsetSpec> ultimos = descripcion.partitions().stream().collect(
				Collectors.toMap(p -> new TopicPartition(nombre, p.partition()), p -> OffsetSpec.latest()));
		Map<TopicPartition, ListOffsetsResultInfo> finales = esperar(admin.listOffsets(ultimos).all());

		List<TopicDetalle.ParticionDetalle> particiones = descripcion.partitions().stream()
				.map(p -> new TopicDetalle.ParticionDetalle(p.partition(), p.leader() == null ? -1 : p.leader().id(),
						ids(p.replicas()), ids(p.isr()), p.isr().size() == p.replicas().size(),
						finales.get(new TopicPartition(nombre, p.partition())).offset()))
				.toList();
		return new TopicDetalle(nombre, particiones.size(), factorReplicacion(descripcion),
				propiedades.esProtegido(nombre), configs, particiones);
	}

	public TopicResumen crearTopico(CrearTopicRequest request) {
		if (propiedades.esProtegido(request.nombre())) {
			throw new RecursoEnConflictoException(
					"'" + request.nombre() + "' usa un prefijo reservado para topicos del sistema");
		}
		int brokers = esperar(admin.describeCluster().nodes()).size();
		if (request.replicas() > brokers) {
			throw new SolicitudInvalidaException("Se pidieron " + request.replicas() + " replicas, pero hay "
					+ brokers + " brokers activos");
		}
		// Con acks=all, min.insync.replicas debe ser menor que el factor de replicacion para tolerar una caida
		String minInsync = String.valueOf(Math.max(1, request.replicas() - 1));
		NewTopic topico = new NewTopic(request.nombre(), request.particiones(), request.replicas().shortValue())
				.configs(Map.of("retention.ms", request.retentionMs().toString(), "cleanup.policy",
						request.cleanupPolicy(), "min.insync.replicas", minInsync));
		esperar(admin.createTopics(List.of(topico)).all());
		log.info("Topico {} creado: {} particiones, RF {}, cleanup.policy={}, retention.ms={}", request.nombre(),
				request.particiones(), request.replicas(), request.cleanupPolicy(), request.retentionMs());
		return new TopicResumen(request.nombre(), request.particiones(), request.replicas(), false, 0);
	}

	public TopicDetalle actualizarRetencion(String nombre, long retentionMs) {
		return actualizarConfig(nombre, Map.of("retention.ms", String.valueOf(retentionMs)));
	}

	public TopicDetalle actualizarConfig(String nombre, Map<String, String> configs) {
		List<String> noPermitidas = configs.keySet().stream()
				.filter(clave -> !propiedades.configsEditables().contains(clave)).sorted().toList();
		if (!noPermitidas.isEmpty()) {
			throw new SolicitudInvalidaException("Configuraciones no editables: " + noPermitidas
					+ ". Permitidas: " + propiedades.configsEditables());
		}
		if (propiedades.esProtegido(nombre) && configs.containsKey("cleanup.policy")) {
			throw new RecursoEnConflictoException("No se cambia cleanup.policy de '" + nombre
					+ "': los consumidores dependen de esa semantica (delete vs compact)");
		}
		List<AlterConfigOp> operaciones = configs.entrySet().stream()
				.map(e -> new AlterConfigOp(new ConfigEntry(e.getKey(), e.getValue()), AlterConfigOp.OpType.SET))
				.toList();
		esperar(admin.incrementalAlterConfigs(Map.of(recurso(nombre), operaciones)).all());
		log.info("Topico {}: configuracion actualizada {}", nombre, configs);
		return consultarTopico(nombre);
	}

	public TopicDetalle aumentarParticiones(String nombre, int total) {
		if (propiedades.esProtegido(nombre)) {
			throw new RecursoEnConflictoException("No se cambian particiones de '" + nombre
					+ "': romperia el orden por clave (productoId -> particion)");
		}
		int actuales = describir(nombre).partitions().size();
		if (total <= actuales) {
			throw new SolicitudInvalidaException(
					"Kafka solo permite aumentar particiones: el nuevo total debe ser mayor a " + actuales);
		}
		esperar(admin.createPartitions(Map.of(nombre, NewPartitions.increaseTo(total))).all());
		log.info("Topico {}: particiones {} -> {}", nombre, actuales, total);
		return consultarTopico(nombre);
	}

	public void eliminarTopico(String nombre) {
		if (propiedades.esProtegido(nombre)) {
			throw new RecursoEnConflictoException("'" + nombre + "' es un topico del sistema y no se puede eliminar");
		}
		esperar(admin.deleteTopics(List.of(nombre)).all());
		log.info("Topico {} eliminado", nombre);
	}

	// ---------------------------------------------------------------- consumer groups

	public List<GrupoResumen> listarGrupos() {
		List<String> ids = esperar(admin.listConsumerGroups().all()).stream().map(ConsumerGroupListing::groupId)
				.sorted().toList();
		if (ids.isEmpty()) {
			return List.of();
		}
		Map<String, ConsumerGroupDescription> descripciones = esperar(admin.describeConsumerGroups(ids).all());
		return ids.stream().map(id -> {
			ConsumerGroupDescription grupo = descripciones.get(id);
			long lag = offsetsDe(id).stream().mapToLong(GrupoDetalle.OffsetParticion::lag).sum();
			return new GrupoResumen(id, grupo.state().toString(), grupo.members().size(), lag);
		}).toList();
	}

	public GrupoDetalle consultarGrupo(String groupId) {
		ConsumerGroupDescription grupo = esperar(
				admin.describeConsumerGroups(List.of(groupId)).describedGroups().get(groupId));
		List<GrupoDetalle.OffsetParticion> offsets = offsetsDe(groupId);
		if (grupo.state() == ConsumerGroupState.DEAD && grupo.members().isEmpty() && offsets.isEmpty()) {
			throw new RecursoNoEncontradoException("Consumer group '" + groupId + "' no encontrado");
		}
		List<GrupoDetalle.Miembro> miembros = grupo.members().stream()
				.map(m -> new GrupoDetalle.Miembro(m.consumerId(), m.clientId(), m.host(),
						m.assignment().topicPartitions().stream()
								.sorted(Comparator.comparing(TopicPartition::topic)
										.thenComparingInt(TopicPartition::partition))
								.map(TopicPartition::toString).toList()))
				.sorted(Comparator.comparing(GrupoDetalle.Miembro::clientId)).toList();
		long lagTotal = offsets.stream().mapToLong(GrupoDetalle.OffsetParticion::lag).sum();
		return new GrupoDetalle(groupId, grupo.state().toString(), grupo.partitionAssignor(),
				grupo.coordinator() == null ? -1 : grupo.coordinator().id(), miembros, offsets, lagTotal);
	}

	/** Kafka solo acepta mover offsets con el grupo sin consumidores activos (detener el servicio antes). */
	public GrupoDetalle reiniciarOffsets(String groupId, ResetOffsetsRequest request) {
		OffsetSpec spec = "earliest".equals(request.estrategia()) ? OffsetSpec.earliest() : OffsetSpec.latest();
		Map<TopicPartition, OffsetSpec> consulta = describir(request.topico()).partitions().stream()
				.collect(Collectors.toMap(p -> new TopicPartition(request.topico(), p.partition()), p -> spec));
		Map<TopicPartition, OffsetAndMetadata> nuevos = esperar(admin.listOffsets(consulta).all()).entrySet()
				.stream().collect(Collectors.toMap(Map.Entry::getKey, e -> new OffsetAndMetadata(e.getValue().offset())));
		esperar(admin.alterConsumerGroupOffsets(groupId, nuevos).all());
		log.info("Grupo {}: offsets de {} movidos a {}", groupId, request.topico(), request.estrategia());
		return consultarGrupo(groupId);
	}

	public void eliminarGrupo(String groupId) {
		esperar(admin.deleteConsumerGroups(List.of(groupId)).all());
		log.info("Consumer group {} eliminado", groupId);
	}

	// ---------------------------------------------------------------- auxiliares

	private List<GrupoDetalle.OffsetParticion> offsetsDe(String groupId) {
		Map<TopicPartition, OffsetAndMetadata> confirmados = esperar(
				admin.listConsumerGroupOffsets(groupId).partitionsToOffsetAndMetadata()).entrySet().stream()
				.filter(e -> e.getValue() != null)
				.collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
		if (confirmados.isEmpty()) {
			return List.of();
		}
		Map<TopicPartition, ListOffsetsResultInfo> finales = esperar(admin.listOffsets(confirmados.keySet().stream()
				.collect(Collectors.toMap(Function.identity(), tp -> OffsetSpec.latest()))).all());
		return confirmados.entrySet().stream()
				.sorted(Comparator.comparing((Map.Entry<TopicPartition, OffsetAndMetadata> e) -> e.getKey().topic())
						.thenComparingInt(e -> e.getKey().partition()))
				.map(e -> {
					long consumido = e.getValue().offset();
					long fin = finales.get(e.getKey()).offset();
					return new GrupoDetalle.OffsetParticion(e.getKey().topic(), e.getKey().partition(), consumido,
							fin, Math.max(0, fin - consumido));
				}).toList();
	}

	private TopicDescription describir(String nombre) {
		return esperar(admin.describeTopics(List.of(nombre)).topicNameValues().get(nombre));
	}

	private static ConfigResource recurso(String nombre) {
		return new ConfigResource(ConfigResource.Type.TOPIC, nombre);
	}

	private static int factorReplicacion(TopicDescription descripcion) {
		List<TopicPartitionInfo> particiones = descripcion.partitions();
		return particiones.isEmpty() ? 0 : particiones.get(0).replicas().size();
	}

	private static List<Integer> ids(List<Node> nodos) {
		return nodos.stream().map(Node::id).toList();
	}

	private <T> T esperar(KafkaFuture<T> futuro) {
		try {
			return futuro.get(propiedades.timeoutMs(), TimeUnit.MILLISECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new KafkaNoDisponibleException("Operacion interrumpida", e);
		} catch (TimeoutException e) {
			throw new KafkaNoDisponibleException("Kafka no respondio a tiempo", e);
		} catch (ExecutionException e) {
			throw traducir(e.getCause());
		}
	}

	private RuntimeException traducir(Throwable causa) {
		if (causa instanceof TopicExistsException) {
			return new RecursoEnConflictoException("El topico ya existe");
		}
		if (causa instanceof UnknownTopicOrPartitionException) {
			return new RecursoNoEncontradoException("Topico no encontrado");
		}
		if (causa instanceof GroupIdNotFoundException) {
			return new RecursoNoEncontradoException("Consumer group no encontrado");
		}
		if (causa instanceof GroupNotEmptyException || causa instanceof UnknownMemberIdException) {
			return new RecursoEnConflictoException(
					"El consumer group tiene consumidores activos; detenga el servicio consumidor antes");
		}
		if (causa instanceof InvalidReplicationFactorException || causa instanceof InvalidPartitionsException
				|| causa instanceof InvalidConfigurationException || causa instanceof InvalidTopicException
				|| causa instanceof InvalidRequestException || causa instanceof PolicyViolationException) {
			return new SolicitudInvalidaException(causa.getMessage());
		}
		return new KafkaNoDisponibleException("No se pudo completar la operacion en Kafka", causa);
	}
}
