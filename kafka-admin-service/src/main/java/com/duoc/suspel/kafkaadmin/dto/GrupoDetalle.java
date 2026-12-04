package com.duoc.suspel.kafkaadmin.dto;

import java.util.List;

/** Estado de un consumer group: quien consume que particion y cuanto le falta (lag). */
public record GrupoDetalle(String groupId, String estado, String asignador, int coordinador, List<Miembro> miembros,
		List<OffsetParticion> offsets, long lagTotal) {

	public record Miembro(String consumerId, String clientId, String host, List<String> particiones) {
	}

	public record OffsetParticion(String topico, int particion, long offsetConsumido, long offsetFinal, long lag) {
	}
}
