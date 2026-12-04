package com.duoc.suspel.procesador.streaming.metricas;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MovimientoRegistroRepository extends JpaRepository<MovimientoRegistro, String> {

	List<MovimientoRegistro> findTop20ByOrderByProcesadoEnDesc();
}
