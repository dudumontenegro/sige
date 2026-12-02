package br.edu.uniesp.sige.dto;

import br.edu.uniesp.sige.dto.PedidoResponse.Referencia;
import br.edu.uniesp.sige.model.AlteracaoPedido;
import br.edu.uniesp.sige.model.Colaborador;
import br.edu.uniesp.sige.model.StatusAlteracao;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record AlteracaoPedidoResponse(
        Long id,
        Long pedidoId,
        Long itemId,
        StatusAlteracao status,
        Dados anterior,
        Dados novo,
        Referencia solicitante,
        LocalDateTime solicitadaEm,
        Referencia avaliador,
        LocalDateTime avaliadaEm,
        Ciencia ciencia) {

    /** Valores do item e prazo do pedido; {@code valorUnitario} × {@code quantidade} = {@code subtotal}. */
    public record Dados(String especificacao, int quantidade, BigDecimal valorUnitario, BigDecimal subtotal, LocalDate prazo) {}

    public record Ciencia(boolean registrada, Referencia colaborador, LocalDateTime em) {}

    public static AlteracaoPedidoResponse de(AlteracaoPedido a) {
        return new AlteracaoPedidoResponse(
                a.getId(), a.getPedido().getId(), a.getItem().getId(), a.getStatus(),
                dados(a.getEspecificacaoAnterior(), a.getQuantidadeAnterior(), a.getValorAnterior(), a.getPrazoAnterior()),
                dados(a.getNovaEspecificacao(), a.getNovaQuantidade(), a.getNovoValor(), a.getNovoPrazo()),
                ref(a.getSolicitante()), a.getSolicitadaEm(),
                ref(a.getAvaliador()), a.getAvaliadaEm(),
                new Ciencia(a.temCiencia(), ref(a.getCiente()), a.getCienciaEm()));
    }

    private static Dados dados(String especificacao, int quantidade, BigDecimal valor, LocalDate prazo) {
        return new Dados(especificacao, quantidade, valor, valor.multiply(BigDecimal.valueOf(quantidade)), prazo);
    }

    private static Referencia ref(Colaborador c) {
        return c == null ? null : new Referencia(c.getId(), c.getNome());
    }
}
