package com.duoc.suspel.procesador.streaming.metricas;

import com.duoc.suspel.procesador.streaming.evento.MovimientoInventarioEvento;
import com.duoc.suspel.procesador.streaming.evento.TipoMovimiento;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Logica de negocio del grupo procesador-metricas: historial y metricas de movimientos por bodega. */
@Service
public class MetricasInventarioService {

	private static final Logger log = LoggerFactory.getLogger(MetricasInventarioService.class);

	private final MovimientoRegistroRepository repository;

	public MetricasInventarioService(MovimientoRegistroRepository repository) {
		this.repository = repository;
	}

	@Transactional
	public boolean registrar(MovimientoInventarioEvento evento, int particion, long offset) {
		evento.validar();
		if (repository.existsById(evento.eventoId())) {
			log.info("Metricas: evento {} ya registrado (relectura), se omite", evento.eventoId());
			return false;
		}
		repository.save(new MovimientoRegistro(evento.eventoId(), evento.tipo(), evento.productoId(), evento.nombre(),
				evento.imo(), evento.bodega(), evento.cantidadAnterior(), evento.cantidadNueva(), evento.variacion(),
				evento.usuario(), evento.fecha(), particion, offset, Instant.now()));
		log.info("Metricas: {} producto={} bodega={} variacion={} (particion={} offset={})", evento.tipo(),
				evento.productoId(), evento.bodega(), evento.variacion(), particion, offset);
		return true;
	}

	@Transactional(readOnly = true)
	public ResumenMetricas resumen() {
		List<MovimientoRegistro> todos = repository.findAll();
		Map<TipoMovimiento, Long> porTipo = new EnumMap<>(TipoMovimiento.class);
		Map<String, MetricaBodega> porBodega = new TreeMap<>();
		for (MovimientoRegistro m : todos) {
			porTipo.merge(m.getTipo(), 1L, Long::sum);
			int variacion = m.getVariacion() == null ? 0 : m.getVariacion();
			porBodega.merge(m.getBodega(), new MetricaBodega(m.getBodega(), 1, variacion, Math.max(0, -variacion)),
					MetricaBodega::sumar);
		}
		return new ResumenMetricas(todos.size(), porTipo, List.copyOf(porBodega.values()),
				repository.findTop20ByOrderByProcesadoEnDesc());
	}

	public record ResumenMetricas(long totalMovimientos, Map<TipoMovimiento, Long> porTipo,
			List<MetricaBodega> porBodega, List<MovimientoRegistro> ultimos) {
	}

	/** variacionNeta: suma de cambios de stock; unidadesRetiradas: suma de las disminuciones. */
	public record MetricaBodega(String bodega, long movimientos, long variacionNeta, long unidadesRetiradas) {

		MetricaBodega sumar(MetricaBodega otra) {
			return new MetricaBodega(bodega, movimientos + otra.movimientos, variacionNeta + otra.variacionNeta,
					unidadesRetiradas + otra.unidadesRetiradas);
		}
	}
}
