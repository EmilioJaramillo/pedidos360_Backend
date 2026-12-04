package com.duoc.suspel.procesador.streaming.alertas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.duoc.suspel.procesador.messaging.ErrorRecuperableException;
import com.duoc.suspel.procesador.streaming.evento.EventoInvalidoException;
import com.duoc.suspel.procesador.streaming.evento.MovimientoInventarioEvento;
import com.duoc.suspel.procesador.streaming.evento.TipoMovimiento;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AlertaInventarioServiceTest {

	@Mock
	private AlertaInventarioRepository repository;

	private AlertaInventarioService servicio(boolean canalDisponible) {
		return new AlertaInventarioService(repository, canalDisponible, 100, 50);
	}

	@Test
	void caidaBajoUmbralCriticoGeneraStockCriticoYCaidaBrusca() {
		assertThat(servicio(true).evaluar(movimiento(TipoMovimiento.ACTUALIZACION, 800, 80)))
				.containsExactly(TipoAlerta.STOCK_CRITICO, TipoAlerta.CAIDA_BRUSCA);
	}

	@Test
	void movimientoNormalNoGeneraAlertas() {
		assertThat(servicio(true).evaluar(movimiento(TipoMovimiento.ACTUALIZACION, 800, 700))).isEmpty();
	}

	@Test
	void eliminarProductoConStockGeneraBajaConStock() {
		assertThat(servicio(true).evaluar(movimiento(TipoMovimiento.ELIMINACION, 450, 0)))
				.containsExactly(TipoAlerta.BAJA_CON_STOCK);
	}

	@Test
	void procesarGuardaUnaAlertaPorRegla() {
		servicio(true).procesar(movimiento(TipoMovimiento.ACTUALIZACION, 800, 80));

		verify(repository, times(2)).save(any());
	}

	@Test
	void canalCaidoLanzaErrorRecuperableParaReintentar() {
		assertThatThrownBy(() -> servicio(false).procesar(movimiento(TipoMovimiento.ACTUALIZACION, 800, 80)))
				.isInstanceOf(ErrorRecuperableException.class);
		verify(repository, never()).save(any());
	}

	@Test
	void payloadSinBodegaEsInvalidoYNoSeReintenta() {
		MovimientoInventarioEvento sinBodega = new MovimientoInventarioEvento("e-1", TipoMovimiento.ACTUALIZACION, 1L,
				"Propano", "2.1", " ", 800, 80, -720, "ana", Instant.now(), 1);

		assertThatThrownBy(() -> servicio(true).procesar(sinBodega)).isInstanceOf(EventoInvalidoException.class)
				.isInstanceOf(IllegalArgumentException.class);
	}

	private MovimientoInventarioEvento movimiento(TipoMovimiento tipo, int anterior, int nueva) {
		return new MovimientoInventarioEvento("e-" + tipo + anterior + nueva, tipo, 1L, "Propano", "2.1", "Bodega 5",
				anterior, nueva, nueva - anterior, "ana", Instant.now(), 1);
	}
}
