package br.edu.uniesp.sige.dto;

import br.edu.uniesp.sige.model.FormaPagamento;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record PagamentoRequest(
        @NotNull @Positive Long responsavelId,
        @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal valor,
        @NotNull FormaPagamento forma
) {}
