package com.duoc.suspel.service;

import com.duoc.suspel.entity.ProductoSuspel;
import com.duoc.suspel.messaging.InventarioEventPublisher;
import com.duoc.suspel.messaging.TipoEvento;
import com.duoc.suspel.repository.ProductoSuspelRepository;
import com.duoc.suspel.messaging.producer.StreamingEventPublisher;
import com.duoc.suspel.model.TipoMovimiento;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Cada cambio de inventario se publica por dos canales independientes:
 * RabbitMQ (tareas operacionales: auditoria, alertas, fichas) y Kafka (stream historico y estado de stock).
 */
@Service
public class ProductoSuspelServiceImpl implements ProductoSuspelService {

	private final ProductoSuspelRepository repository;
	private final InventarioEventPublisher eventos;
	private final StreamingEventPublisher streaming;
	private final int umbralStockBajo;

	public ProductoSuspelServiceImpl(ProductoSuspelRepository repository, InventarioEventPublisher eventos,
			StreamingEventPublisher streaming, @Value("${suspel.inventario.umbral-stock-bajo}") int umbralStockBajo) {
		this.repository = repository;
		this.eventos = eventos;
		this.streaming = streaming;
		this.umbralStockBajo = umbralStockBajo;
	}

	@Override
	public List<ProductoSuspel> listar() {
		return repository.findAll();
	}

	@Override
	public Optional<ProductoSuspel> buscarPorId(Long id) {
		return repository.findById(id);
	}

	@Override
	public ProductoSuspel guardar(ProductoSuspel producto) {
		producto.setId(null);
		ProductoSuspel guardado = repository.save(producto);
		eventos.publicar(TipoEvento.PRODUCTO_CREADO, guardado);
		eventos.publicar(TipoEvento.FICHA_SOLICITADA, guardado);
		verificarStock(guardado);
		streaming.publicarMovimiento(TipoMovimiento.CREACION, guardado, null);
		return guardado;
	}

	@Override
	public Optional<ProductoSuspel> actualizar(Long id, ProductoSuspel producto) {
		return repository.findById(id).map(existente -> {
			Integer cantidadAnterior = existente.getCantidad();
			existente.setNombre(producto.getNombre());
			existente.setImo(producto.getImo());
			existente.setBodega(producto.getBodega());
			existente.setCantidad(producto.getCantidad());
			ProductoSuspel actualizado = repository.save(existente);
			eventos.publicar(TipoEvento.PRODUCTO_ACTUALIZADO, actualizado);
			verificarStock(actualizado);
			streaming.publicarMovimiento(TipoMovimiento.ACTUALIZACION, actualizado, cantidadAnterior);
			return actualizado;
		});
	}

	@Override
	public boolean eliminar(Long id) {
		Optional<ProductoSuspel> existente = repository.findById(id);
		if (existente.isEmpty()) {
			return false;
		}
		repository.deleteById(id);
		eventos.publicar(TipoEvento.PRODUCTO_ELIMINADO, existente.get());
		streaming.publicarMovimiento(TipoMovimiento.ELIMINACION, existente.get(), existente.get().getCantidad());
		return true;
	}

	private void verificarStock(ProductoSuspel producto) {
		if (producto.getCantidad() != null && producto.getCantidad() < umbralStockBajo) {
			eventos.publicar(TipoEvento.STOCK_BAJO, producto);
		}
	}
}
