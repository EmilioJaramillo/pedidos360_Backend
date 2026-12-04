package com.duoc.suspel.procesador.streaming.alertas;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertaInventarioRepository extends JpaRepository<AlertaInventario, Long> {

	boolean existsByEventoIdAndTipo(String eventoId, TipoAlerta tipo);

	List<AlertaInventario> findTop50ByOrderByIdDesc();
}
