package com.duoc.suspel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.duoc.suspel.entity.ProductoSuspel;
import com.duoc.suspel.messaging.InventarioEventPublisher;
import com.duoc.suspel.messaging.TipoEvento;
import com.duoc.suspel.repository.ProductoSuspelRepository;
import com.duoc.suspel.messaging.producer.StreamingEventPublisher;
import com.duoc.suspel.model.TipoMovimiento;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductoSuspelServiceImplTest {

	@Mock
	private ProductoSuspelRepository repository;

	@Mock
	private InventarioEventPublisher eventos;

	@Mock
	private StreamingEventPublisher streaming;

	private ProductoSuspelServiceImpl service;

	@BeforeEach
	void setUp() {
		service = new ProductoSuspelServiceImpl(repository, eventos, streaming, 300);
	}

	@Test
	void crearPublicaCreadoYFichaEnRabbitYMovimientoEnKafka() {
		ProductoSuspel producto = producto(1L, 500);
		when(repository.save(any())).thenReturn(producto);

		service.guardar(producto);

		verify(eventos).publicar(TipoEvento.PRODUCTO_CREADO, producto);
		verify(eventos).publicar(TipoEvento.FICHA_SOLICITADA, producto);
		verify(eventos, never()).publicar(eq(TipoEvento.STOCK_BAJO), any());
		verify(streaming).publicarMovimiento(TipoMovimiento.CREACION, producto, null);
	}

	@Test
	void actualizarBajoUmbralPublicaStockBajoYCantidadAnterior() {
		ProductoSuspel existente = producto(2L, 800);
		when(repository.findById(2L)).thenReturn(Optional.of(existente));
		when(repository.save(existente)).thenReturn(existente);

		service.actualizar(2L, producto(null, 120));

		verify(eventos).publicar(TipoEvento.PRODUCTO_ACTUALIZADO, existente);
		verify(eventos).publicar(TipoEvento.STOCK_BAJO, existente);
		verify(streaming).publicarMovimiento(TipoMovimiento.ACTUALIZACION, existente, 800);
		assertThat(existente.getCantidad()).isEqualTo(120);
	}

	@Test
	void eliminarPublicaEliminacionEnAmbosCanales() {
		ProductoSuspel existente = producto(3L, 450);
		when(repository.findById(3L)).thenReturn(Optional.of(existente));

		assertThat(service.eliminar(3L)).isTrue();

		verify(eventos).publicar(TipoEvento.PRODUCTO_ELIMINADO, existente);
		verify(streaming).publicarMovimiento(TipoMovimiento.ELIMINACION, existente, 450);
	}

	@Test
	void eliminarInexistenteNoPublica() {
		when(repository.findById(9L)).thenReturn(Optional.empty());

		assertThat(service.eliminar(9L)).isFalse();
		verify(eventos, never()).publicar(any(), any());
		verify(streaming, never()).publicarMovimiento(any(), any(), any());
	}

	private ProductoSuspel producto(Long id, int cantidad) {
		ProductoSuspel p = new ProductoSuspel();
		p.setId(id);
		p.setNombre("Propano");
		p.setImo("Clase 2.1 - Gas Inflamable");
		p.setBodega("Bodega A-01");
		p.setCantidad(cantidad);
		return p;
	}
}
