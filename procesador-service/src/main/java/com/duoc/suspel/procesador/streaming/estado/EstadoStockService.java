package com.duoc.suspel.procesador.streaming.estado;

import com.duoc.suspel.procesador.streaming.evento.EstadoStockEvento;
import com.duoc.suspel.procesador.streaming.evento.EventoInvalidoException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Logica del grupo procesador-estado: mantiene el stock actual por producto a partir del topico compactado. */
@Service
public class EstadoStockService {

	private static final Logger log = LoggerFactory.getLogger(EstadoStockService.class);

	private final EstadoStockRepository repository;

	public EstadoStockService(EstadoStockRepository repository) {
		this.repository = repository;
	}

	@Transactional
	public void aplicar(String clave, EstadoStockEvento evento) {
		if (evento == null) {
			eliminar(clave);
			return;
		}
		evento.validar(clave);
		EstadoStock estado = repository.findById(evento.productoId()).orElseGet(() -> new EstadoStock(evento.productoId()));
		if (estado.getFecha() != null && estado.getFecha().isAfter(evento.fecha())) {
			log.info("Estado: snapshot antiguo de producto {} ignorado", evento.productoId());
			return;
		}
		estado.actualizar(evento.nombre(), evento.imo(), evento.bodega(), evento.cantidad(), evento.umbralStockBajo(),
				evento.stockBajo(), evento.actualizadoPor(), evento.fecha());
		repository.save(estado);
		log.info("Estado: producto={} bodega={} cantidad={} stockBajo={}", evento.productoId(), evento.bodega(),
				evento.cantidad(), evento.stockBajo());
	}

	private void eliminar(String clave) {
		Long productoId;
		try {
			productoId = Long.valueOf(clave);
		}
		catch (NumberFormatException | NullPointerException ex) {
			throw new EventoInvalidoException("tombstone con clave invalida: " + clave);
		}
		repository.deleteById(productoId);
		log.info("Estado: tombstone recibido, producto {} eliminado del estado", productoId);
	}

	@Transactional(readOnly = true)
	public ResumenEstado resumen() {
		List<EstadoStock> productos = repository.findAllByOrderByBodegaAscNombreAsc();
		Map<String, StockBodega> porBodega = new TreeMap<>();
		for (EstadoStock p : productos) {
			int cantidad = p.getCantidad() == null ? 0 : p.getCantidad();
			porBodega.merge(p.getBodega(), new StockBodega(p.getBodega(), 1, cantidad, p.isStockBajo() ? 1 : 0),
					StockBodega::sumar);
		}
		return new ResumenEstado(productos.size(), List.copyOf(porBodega.values()), productos);
	}

	public record ResumenEstado(int productos, List<StockBodega> porBodega, List<EstadoStock> detalle) {
	}

	public record StockBodega(String bodega, int productos, long unidades, int productosStockBajo) {

		StockBodega sumar(StockBodega otra) {
			return new StockBodega(bodega, productos + otra.productos, unidades + otra.unidades,
					productosStockBajo + otra.productosStockBajo);
		}
	}
}
