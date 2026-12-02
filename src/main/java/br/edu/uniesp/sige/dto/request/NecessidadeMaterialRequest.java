package br.edu.uniesp.sige.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record NecessidadeMaterialRequest(
        @NotNull @Positive Long materialId,
        @NotNull @Positive @Digits(integer = 11, fraction = 3) BigDecimal quantidade) {}
