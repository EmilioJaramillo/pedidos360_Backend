package com.duoc.suspel.messaging.producer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.duoc.suspel.config.kafka.KafkaTopicsProperties;
import com.duoc.suspel.entity.ProductoSuspel;
import com.duoc.suspel.model.EstadoStockEvento;
import com.duoc.suspel.model.MovimientoInventarioEvento;
import com.duoc.suspel.model.TipoMovimiento;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;

@ExtendWith(MockitoExtension.class)
class KafkaStreamingPublisherTest {

	private static final KafkaTopicsProperties PROPS = new KafkaTopicsProperties(
			new KafkaTopicsProperties.Topics("t.movimientos", "t.estado"), 3, 3);

	@Mock
	private KafkaTemplate<String, Object> kafkaTemplate;

	private KafkaStreamingPublisher publisher;

	@BeforeEach
	void setUp() {
		publisher = new KafkaStreamingPublisher(kafkaTemplate, PROPS, 300);
	}

	@Test
	void actualizacionPublicaMovimientoConVariacionYEstadoConStockBajo() {
		when(kafkaTemplate.send(any(String.class), any(String.class), any())).thenReturn(new CompletableFuture<>());

		publisher.publicarMovimiento(TipoMovimiento.ACTUALIZACION, producto(7L, 120), 800);

		ArgumentCaptor<Object> movimiento = ArgumentCaptor.forClass(Object.class);
		verify(kafkaTemplate).send(eq("t.movimientos"), eq("7"), movimiento.capture());
		MovimientoInventarioEvento evento = (MovimientoInventarioEvento) movimiento.getValue();
		assertThat(evento.eventoId()).isNotBlank();
		assertThat(evento.cantidadAnterior()).isEqualTo(800);
		assertThat(evento.cantidadNueva()).isEqualTo(120);
		assertThat(evento.variacion()).isEqualTo(-680);

		ArgumentCaptor<Object> estado = ArgumentCaptor.forClass(Object.class);
		verify(kafkaTemplate).send(eq("t.estado"), eq("7"), estado.capture());
		assertThat(((EstadoStockEvento) estado.getValue()).stockBajo()).isTrue();
	}

	@Test
	void eliminacionPublicaTombstoneEnTopicoCompactado() {
		when(kafkaTemplate.send(any(String.class), any(String.class), any())).thenReturn(new CompletableFuture<>());

		publisher.publicarMovimiento(TipoMovimiento.ELIMINACION, producto(7L, 450), 450);

		verify(kafkaTemplate).send(eq("t.estado"), eq("7"), isNull());
	}

	@Test
	void unFalloDeKafkaNoSePropagaALaOperacionDeInventario() {
		when(kafkaTemplate.send(any(String.class), any(String.class), any()))
				.thenThrow(new KafkaException("metadata no disponible"));

		assertThatCode(() -> publisher.publicarMovimiento(TipoMovimiento.CREACION, producto(1L, 500), null))
				.doesNotThrowAnyException();
	}

	private ProductoSuspel producto(Long id, int cantidad) {
		ProductoSuspel p = new ProductoSuspel();
		p.setId(id);
		p.setNombre("Propano");
		p.setImo("2.1");
		p.setBodega("Bodega 5");
		p.setCantidad(cantidad);
		return p;
	}
}
