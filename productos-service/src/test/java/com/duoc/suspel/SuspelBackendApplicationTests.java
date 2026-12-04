package com.duoc.suspel;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** Verifica que el contexto arranca sin intentar crear topicos (no hay brokers Kafka en la prueba). */
@SpringBootTest(properties = "spring.kafka.admin.auto-create=false")
class SuspelBackendApplicationTests {

	@Test
	void contextLoads() {
	}
}
