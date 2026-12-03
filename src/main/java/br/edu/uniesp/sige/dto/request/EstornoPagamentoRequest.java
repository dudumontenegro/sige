package br.edu.uniesp.sige.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record EstornoPagamentoRequest(@NotNull @Positive Long responsavelId) {}
