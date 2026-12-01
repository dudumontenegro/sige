package br.edu.uniesp.sige.dto.response;

import br.edu.uniesp.sige.model.Pedido;
import br.edu.uniesp.sige.model.StatusPedido;
import java.time.LocalDate;

public record PedidoProducaoResponse(Long id, StatusPedido status, LocalDate prazoEntrega,
                                    boolean materiaisConferidos) {
    public static PedidoProducaoResponse de(Pedido pedido) {
        return new PedidoProducaoResponse(pedido.getId(), pedido.getStatus(), pedido.getPrazoEntrega(),
                pedido.isMateriaisConferidos());
    }
}
