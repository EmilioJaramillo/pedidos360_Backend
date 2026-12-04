package com.duoc.suspel.procesador.streaming.estado;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EstadoStockRepository extends JpaRepository<EstadoStock, Long> {

	List<EstadoStock> findAllByOrderByBodegaAscNombreAsc();
}
