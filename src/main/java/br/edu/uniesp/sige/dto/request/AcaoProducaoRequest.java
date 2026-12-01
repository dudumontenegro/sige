package br.edu.uniesp.sige.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AcaoProducaoRequest(@NotNull @Positive Long colaboradorId) {}
