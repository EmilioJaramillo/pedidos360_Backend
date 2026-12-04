package com.duoc.suspel.kafkaadmin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.duoc.suspel.kafkaadmin.config.CorsConfig;
import com.duoc.suspel.kafkaadmin.config.SecurityConfig;
import com.duoc.suspel.kafkaadmin.dto.TopicResumen;
import com.duoc.suspel.kafkaadmin.exception.RecursoEnConflictoException;
import com.duoc.suspel.kafkaadmin.exception.RecursoNoEncontradoException;
import com.duoc.suspel.kafkaadmin.service.KafkaAdminService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(TopicController.class)
@Import({ SecurityConfig.class, CorsConfig.class })
class TopicControllerTest {

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private KafkaAdminService service;

	@MockitoBean
	private JwtDecoder jwtDecoder;

	private RequestPostProcessor token() {
		return jwt().authorities(new SimpleGrantedAuthority("SCOPE_suspel-api/productos-access"));
	}

	@Test
	void sinTokenResponde401() throws Exception {
		mvc.perform(get("/api/kafka/topics")).andExpect(status().isUnauthorized());
	}

	@Test
	void listarConTokenResponde200() throws Exception {
		when(service.listarTopicos())
				.thenReturn(List.of(new TopicResumen("suspel.inventario.movimientos", 3, 3, true, 0)));

		mvc.perform(get("/api/kafka/topics").with(token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].replicationFactor").value(3));
	}

	@Test
	void crearTopicoValidoResponde201() throws Exception {
		when(service.crearTopico(any())).thenReturn(new TopicResumen("lab-reportes", 3, 3, false, 0));

		mvc.perform(post("/api/kafka/topics").with(token()).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nombre":"lab-reportes","particiones":3,"replicas":3,"retentionMs":86400000,"cleanupPolicy":"delete"}"""))
				.andExpect(status().isCreated())
				.andExpect(header().string("Location", "/api/kafka/topics/lab-reportes"));
	}

	@Test
	void replicasMayoresATresYPoliticaInvalidaResponden400() throws Exception {
		mvc.perform(post("/api/kafka/topics").with(token()).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nombre":"lab-reportes","particiones":3,"replicas":4,"retentionMs":86400000,"cleanupPolicy":"borrar"}"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.replicas").exists())
				.andExpect(jsonPath("$.campos.cleanupPolicy").exists());
		verify(service, never()).crearTopico(any());
	}

	@Test
	void retencionMenorAUnMinutoResponde400() throws Exception {
		mvc.perform(patch("/api/kafka/topics/lab-reportes/retention").with(token())
				.contentType(MediaType.APPLICATION_JSON).content("{\"retentionMs\":1000}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.retentionMs").value("minimo 60000 ms"));
	}

	@Test
	void aumentarParticionesDeTopicoInexistenteResponde404() throws Exception {
		when(service.aumentarParticiones(any(), anyInt())).thenThrow(new RecursoNoEncontradoException("Topico no encontrado"));

		mvc.perform(patch("/api/kafka/topics/lab-x/partitions").with(token())
				.contentType(MediaType.APPLICATION_JSON).content("{\"total\":6}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void eliminarTopicoDelSistemaResponde409() throws Exception {
		doThrow(new RecursoEnConflictoException("'suspel.inventario.estado' es un topico del sistema y no se puede eliminar"))
				.when(service).eliminarTopico("suspel.inventario.estado");

		mvc.perform(delete("/api/kafka/topics/suspel.inventario.estado").with(token()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.mensaje").value(
						"'suspel.inventario.estado' es un topico del sistema y no se puede eliminar"));
	}

	@Test
	void eliminarTopicoInternoResponde400() throws Exception {
		mvc.perform(delete("/api/kafka/topics/__consumer_offsets").with(token())).andExpect(status().isBadRequest());
		verify(service, never()).eliminarTopico(any());
	}
}
