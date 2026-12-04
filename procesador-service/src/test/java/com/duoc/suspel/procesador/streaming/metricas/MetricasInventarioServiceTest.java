package com.duoc.suspel.procesador.streaming.metricas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.duoc.suspel.procesador.streaming.evento.MovimientoInventarioEvento;
import com.duoc.suspel.procesador.streaming.evento.TipoMovimiento;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MetricasInventarioServiceTest {

	@Mock
	private MovimientoRegistroRepository repository;

	@InjectMocks
	private MetricasInventarioService service;

	@Test
	void eventoNuevoSeRegistraConParticionYOffset() {
		when(repository.existsById("e-1")).thenReturn(false);

		assertThat(service.registrar(evento("e-1", "Bodega 5", -200), 2, 15L)).isTrue();
		verify(repository).save(any());
	}

	@Test
	void eventoRepetidoSeOmite() {
		when(repository.existsById("e-1")).thenReturn(true);

		assertThat(service.registrar(evento("e-1", "Bodega 5", -200), 2, 15L)).isFalse();
		verify(repository, never()).save(any());
	}

	@Test
	void resumenAgrupaPorBodega() {
		when(repository.findAll()).thenReturn(List.of(registro("a", "Bodega 5", -200), registro("b", "Bodega 5", 50),
				registro("c", "Bodega 6", 300)));

		var resumen = service.resumen();

		assertThat(resumen.totalMovimientos()).isEqualTo(3);
		assertThat(resumen.porBodega()).first().satisfies(b -> {
			assertThat(b.bodega()).isEqualTo("Bodega 5");
			assertThat(b.movimientos()).isEqualTo(2);
			assertThat(b.variacionNeta()).isEqualTo(-150);
			assertThat(b.unidadesRetiradas()).isEqualTo(200);
		});
	}

	private MovimientoInventarioEvento evento(String id, String bodega, int variacion) {
		return new MovimientoInventarioEvento(id, TipoMovimiento.ACTUALIZACION, 1L, "Propano", "2.1", bodega, 500,
				500 + variacion, variacion, "ana", Instant.now(), 1);
	}

	private MovimientoRegistro registro(String id, String bodega, int variacion) {
		return new MovimientoRegistro(id, TipoMovimiento.ACTUALIZACION, 1L, "Propano", "2.1", bodega, 500,
				500 + variacion, variacion, "ana", Instant.now(), 0, 0L, Instant.now());
	}
}
