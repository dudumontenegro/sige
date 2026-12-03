package br.edu.uniesp.sige.dto;

import br.edu.uniesp.sige.model.FormaPagamento;
import br.edu.uniesp.sige.model.Pagamento;
import java.math.BigDecimal;

public record PagamentoResponse(
        Long id,
        BigDecimal valor,
        FormaPagamento forma,
        boolean estornado
) {
    public static PagamentoResponse de(Pagamento pagamento) {
        return new PagamentoResponse(
                pagamento.getId(),
                pagamento.getValor(),
                pagamento.getForma(),
                pagamento.isEstornado());
    }
}