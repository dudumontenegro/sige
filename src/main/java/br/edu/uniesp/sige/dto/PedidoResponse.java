package br.edu.uniesp.sige.dto;

import br.edu.uniesp.sige.model.Canal;
import br.edu.uniesp.sige.model.Colaborador;
import br.edu.uniesp.sige.model.ItemPedido;
import br.edu.uniesp.sige.model.Pedido;
import br.edu.uniesp.sige.model.StatusPedido;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record PedidoResponse(
        Long id,
        StatusPedido status,
        Canal canal,
        Referencia cliente,
        Referencia atendente,
        Referencia produtor,
        Referencia entregador,
        LocalDateTime criadoEm,
        LocalDate prazoEntrega,
        boolean atrasado,
        LocalDateTime entregueEm,
        String motivoCancelamento,
        boolean materiaisConferidos,
        List<Item> itens,
        BigDecimal total,
        BigDecimal totalPago,
        BigDecimal saldo) {

    public record Referencia(Long id, String nome) {}

    public record Item(Long id, String produto, int quantidade, String especificacao,
                       BigDecimal valorUnitario, BigDecimal subtotal) {}

    public static PedidoResponse de(Pedido p) {
        return new PedidoResponse(
                p.getId(), p.getStatus(), p.getCanal(),
                new Referencia(p.getCliente().getId(), p.getCliente().getNome()),
                ref(p.getAtendente()), ref(p.getProdutor()), ref(p.getEntregador()),
                p.getCriadoEm(), p.getPrazoEntrega(), p.estaAtrasado(LocalDate.now()),
                p.getEntregueEm(), p.getMotivoCancelamento(), p.isMateriaisConferidos(),
                p.getItens().stream().map(PedidoResponse::item).toList(),
                p.total(), p.totalPago(), p.saldo());
    }

    private static Referencia ref(Colaborador c) {
        return c == null ? null : new Referencia(c.getId(), c.getNome());
    }

    private static Item item(ItemPedido i) {
        return new Item(i.getId(), i.getProduto(), i.getQuantidade(), i.getEspecificacao(),
                i.getValorUnitario(), i.subtotal());
    }
}
