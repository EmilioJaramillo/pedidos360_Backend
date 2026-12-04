package com.duoc.suspel.procesador;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** Verifica que el contexto arranca; los listeners Kafka no se inician porque no hay brokers en la prueba. */
@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
class ProcesadorServiceApplicationTests {

	@Test
	void contextLoads() {
	}
}
