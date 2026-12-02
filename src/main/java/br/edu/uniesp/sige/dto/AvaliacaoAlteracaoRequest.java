package br.edu.uniesp.sige.dto;

import jakarta.validation.constraints.NotNull;

/** Colaborador que aprova, rejeita ou registra ciência de uma alteração. */
public record AvaliacaoAlteracaoRequest(@NotNull Long colaboradorId) {}
