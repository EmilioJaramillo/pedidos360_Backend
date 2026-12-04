package com.duoc.suspel.kafkaadmin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.duoc.suspel.kafkaadmin.config.KafkaAdminProperties;
import com.duoc.suspel.kafkaadmin.dto.CrearTopicRequest;
import com.duoc.suspel.kafkaadmin.exception.RecursoEnConflictoException;
import com.duoc.suspel.kafkaadmin.exception.RecursoNoEncontradoException;
import com.duoc.suspel.kafkaadmin.exception.SolicitudInvalidaException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.CreateTopicsResult;
import org.apache.kafka.clients.admin.DeleteTopicsResult;
import org.apache.kafka.clients.admin.DescribeClusterResult;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.KafkaFuture;
import org.apache.kafka.common.Node;
import org.apache.kafka.common.errors.UnknownTopicOrPartitionException;
import org.apache.kafka.common.internals.KafkaFutureImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class KafkaAdminServiceTest {

	private AdminClient admin;
	private KafkaAdminService service;

	@BeforeEach
	void setUp() {
		admin = mock(AdminClient.class);
		service = new KafkaAdminService(admin, new KafkaAdminProperties(1000, List.of("suspel.", "__"),
				List.of("retention.ms", "cleanup.policy", "segment.ms")));
	}

	@Test
	void crearConMasReplicasQueBrokersEsInvalido() {
		brokersActivos(2);

		assertThatThrownBy(() -> service.crearTopico(request("lab-reportes", 3)))
				.isInstanceOf(SolicitudInvalidaException.class).hasMessageContaining("2 brokers");
		verify(admin, never()).createTopics(anyCollection());
	}

	@Test
	@SuppressWarnings("unchecked")
	void crearTopicoAjustaMinInsyncAlFactorDeReplicacion() {
		brokersActivos(3);
		CreateTopicsResult resultado = mock(CreateTopicsResult.class);
		when(resultado.all()).thenReturn(KafkaFuture.completedFuture(null));
		when(admin.createTopics(anyCollection())).thenReturn(resultado);

		service.crearTopico(request("lab-reportes", 3));

		ArgumentCaptor<Collection<NewTopic>> captor = ArgumentCaptor.forClass(Collection.class);
		verify(admin).createTopics(captor.capture());
		NewTopic topico = captor.getValue().iterator().next();
		assertThat(topico.numPartitions()).isEqualTo(3);
		assertThat(topico.replicationFactor()).isEqualTo((short) 3);
		assertThat(topico.configs()).containsEntry("min.insync.replicas", "2").containsEntry("cleanup.policy", "delete");
	}

	@Test
	void crearConPrefijoDelSistemaEsConflicto() {
		assertThatThrownBy(() -> service.crearTopico(request("suspel.nuevo", 3)))
				.isInstanceOf(RecursoEnConflictoException.class);
	}

	@Test
	void eliminarTopicoProtegidoNoLlamaAKafka() {
		assertThatThrownBy(() -> service.eliminarTopico("suspel.inventario.movimientos"))
				.isInstanceOf(RecursoEnConflictoException.class);
		verify(admin, never()).deleteTopics(anyCollection());
	}

	@Test
	void eliminarTopicoInexistenteSeTraduceA404() {
		KafkaFutureImpl<Void> fallido = new KafkaFutureImpl<>();
		fallido.completeExceptionally(new UnknownTopicOrPartitionException("no existe"));
		DeleteTopicsResult resultado = mock(DeleteTopicsResult.class);
		when(resultado.all()).thenReturn(fallido);
		when(admin.deleteTopics(anyCollection())).thenReturn(resultado);

		assertThatThrownBy(() -> service.eliminarTopico("lab-x")).isInstanceOf(RecursoNoEncontradoException.class);
	}

	@Test
	void configNoEditableEsInvalida() {
		assertThatThrownBy(() -> service.actualizarConfig("lab-x", Map.of("unclean.leader.election.enable", "true")))
				.isInstanceOf(SolicitudInvalidaException.class);
		verify(admin, never()).incrementalAlterConfigs(anyMap());
	}

	@Test
	void cambiarCleanupPolicyDeTopicoProtegidoEsConflicto() {
		assertThatThrownBy(() -> service.actualizarConfig("suspel.inventario.estado", Map.of("cleanup.policy", "delete")))
				.isInstanceOf(RecursoEnConflictoException.class);
		verify(admin, never()).incrementalAlterConfigs(any());
	}

	@Test
	void aumentarParticionesDeTopicoProtegidoEsConflicto() {
		assertThatThrownBy(() -> service.aumentarParticiones("suspel.inventario.movimientos", 6))
				.isInstanceOf(RecursoEnConflictoException.class);
	}

	private void brokersActivos(int cantidad) {
		DescribeClusterResult cluster = mock(DescribeClusterResult.class);
		List<Node> nodos = java.util.stream.IntStream.rangeClosed(1, cantidad)
				.mapToObj(id -> new Node(id, "kafka" + id, 29092)).toList();
		when(cluster.nodes()).thenReturn(KafkaFuture.completedFuture(nodos));
		when(admin.describeCluster()).thenReturn(cluster);
	}

	private CrearTopicRequest request(String nombre, int replicas) {
		return new CrearTopicRequest(nombre, 3, replicas, 86_400_000L, "delete");
	}
}
