package br.edu.uniesp.sige.dto;

import jakarta.validation.constraints.NotNull;

/** Ações que exigem identificar o colaborador (cancelar, entregar, produção, conferência). */
public record AcaoPedidoRequest(@NotNull Long colaboradorId, String motivo) {}
