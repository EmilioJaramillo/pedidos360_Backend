package com.duoc.suspel.kafkaadmin;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** El AdminClient se crea sin conectarse; el contexto arranca aunque no haya brokers. */
@SpringBootTest
class KafkaAdminServiceApplicationTests {

	@Test
	void contextLoads() {
	}
}
