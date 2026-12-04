package com.duoc.suspel.procesador.streaming.estado;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.duoc.suspel.procesador.streaming.evento.EstadoStockEvento;
import com.duoc.suspel.procesador.streaming.evento.EventoInvalidoException;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EstadoStockServiceTest {

	@Mock
	private EstadoStockRepository repository;

	@InjectMocks
	private EstadoStockService service;

	@Test
	void snapshotActualizaElEstadoDelProducto() {
		when(repository.findById(7L)).thenReturn(Optional.empty());

		service.aplicar("7", estado(7L, 120));

		verify(repository).save(any());
	}

	@Test
	void tombstoneEliminaElProducto() {
		service.aplicar("7", null);

		verify(repository).deleteById(7L);
	}

	@Test
	void claveDistintaAlProductoEsInvalida() {
		assertThatThrownBy(() -> service.aplicar("8", estado(7L, 120))).isInstanceOf(EventoInvalidoException.class);
		verify(repository, never()).save(any());
	}

	private EstadoStockEvento estado(Long id, int cantidad) {
		return new EstadoStockEvento(id, "Propano", "2.1", "Bodega 5", cantidad, 300, cantidad < 300, "ana",
				Instant.now(), 1);
	}
}
