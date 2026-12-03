package br.edu.uniesp.sige.dto;

import java.math.BigDecimal;

public record SituacaoFinanceiraResponse(
        BigDecimal total,
        BigDecimal totalPago,
        BigDecimal saldo,
        boolean quitado
) {}
