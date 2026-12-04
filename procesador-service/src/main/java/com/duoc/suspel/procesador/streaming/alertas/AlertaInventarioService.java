package com.duoc.suspel.procesador.streaming.alertas;

import com.duoc.suspel.procesador.messaging.ErrorRecuperableException;
import com.duoc.suspel.procesador.streaming.evento.MovimientoInventarioEvento;
import com.duoc.suspel.procesador.streaming.evento.TipoMovimiento;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Logica del grupo procesador-alertas: evalua cada movimiento en cuasi tiempo real y genera alertas
 * automaticas. Lee el mismo topico que el grupo de metricas, pero con su propio offset.
 */
@Service
public class AlertaInventarioService {

	private static final Logger log = LoggerFactory.getLogger(AlertaInventarioService.class);

	private final AlertaInventarioRepository repository;
	private final boolean canalDisponible;
	private final int umbralCritico;
	private final int caidaBruscaPorcentaje;

	public AlertaInventarioService(AlertaInventarioRepository repository,
			@Value("${suspel.alertas.canal-disponible}") boolean canalDisponible,
			@Value("${suspel.alertas.umbral-critico}") int umbralCritico,
			@Value("${suspel.alertas.caida-brusca-porcentaje}") int caidaBruscaPorcentaje) {
		this.repository = repository;
		this.canalDisponible = canalDisponible;
		this.umbralCritico = umbralCritico;
		this.caidaBruscaPorcentaje = caidaBruscaPorcentaje;
	}

	/** Reglas que aplican al movimiento (sin efectos secundarios; facil de probar). */
	public List<TipoAlerta> evaluar(MovimientoInventarioEvento evento) {
		List<TipoAlerta> alertas = new ArrayList<>();
		int nueva = evento.cantidadNueva();
		Integer anterior = evento.cantidadAnterior();
		if (evento.tipo() == TipoMovimiento.ELIMINACION) {
			if (anterior != null && anterior > 0) {
				alertas.add(TipoAlerta.BAJA_CON_STOCK);
			}
			return alertas;
		}
		if (nueva < umbralCritico) {
			alertas.add(TipoAlerta.STOCK_CRITICO);
		}
		if (anterior != null && anterior > 0 && (anterior - nueva) * 100L >= (long) anterior * caidaBruscaPorcentaje) {
			alertas.add(TipoAlerta.CAIDA_BRUSCA);
		}
		return alertas;
	}

	@Transactional
	public List<TipoAlerta> procesar(MovimientoInventarioEvento evento) {
		evento.validar();
		List<TipoAlerta> alertas = evaluar(evento);
		if (alertas.isEmpty()) {
			return alertas;
		}
		if (!canalDisponible) {
			// Error transitorio: el error handler reintenta y, si persiste, envia el evento a la DLT.
			throw new ErrorRecuperableException("canal de alertas no disponible");
		}
		for (TipoAlerta tipo : alertas) {
			if (repository.existsByEventoIdAndTipo(evento.eventoId(), tipo)) {
				continue;
			}
			String mensaje = mensaje(tipo, evento);
			repository.save(new AlertaInventario(evento.eventoId(), tipo, evento.productoId(), evento.nombre(),
					evento.bodega(), mensaje, evento.fecha(), Instant.now()));
			log.warn("ALERTA {}: {}", tipo, mensaje);
		}
		return alertas;
	}

	public List<AlertaInventario> listar() {
		return repository.findTop50ByOrderByIdDesc();
	}

	private String mensaje(TipoAlerta tipo, MovimientoInventarioEvento e) {
		return switch (tipo) {
			case STOCK_CRITICO -> "%s quedo con %d unidades en %s (umbral critico %d)".formatted(e.nombre(),
					e.cantidadNueva(), e.bodega(), umbralCritico);
			case CAIDA_BRUSCA -> "%s bajo de %d a %d unidades en %s en un solo movimiento".formatted(e.nombre(),
					e.cantidadAnterior(), e.cantidadNueva(), e.bodega());
			case BAJA_CON_STOCK -> "%s fue eliminado de %s con %d unidades aun registradas".formatted(e.nombre(),
					e.bodega(), e.cantidadAnterior());
		};
	}
}
