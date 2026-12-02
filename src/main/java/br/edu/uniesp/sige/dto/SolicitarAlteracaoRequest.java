package br.edu.uniesp.sige.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/** {@code novoValor} é o preço unitário do item; o novo subtotal é novoValor × novaQuantidade. */
public record SolicitarAlteracaoRequest(
        @NotNull Long itemId,
        @NotNull Long solicitanteId,
        @NotBlank @Size(max = 4000) String novaEspecificacao,
        @NotNull @Positive Integer novaQuantidade,
        @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 2) BigDecimal novoValor,
        @NotNull @FutureOrPresent LocalDate novoPrazo) {}
