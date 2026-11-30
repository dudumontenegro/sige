package br.edu.uniesp.sige.dto;

import java.math.BigDecimal;

public record TotalResponse(Long pedidoId, int quantidadeItens, BigDecimal total, BigDecimal totalPago, BigDecimal saldo) {}
