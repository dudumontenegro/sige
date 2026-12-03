package br.edu.uniesp.sige.service;

import br.edu.uniesp.sige.dto.PagamentoRequest;
import br.edu.uniesp.sige.dto.PagamentoResponse;
import br.edu.uniesp.sige.dto.SituacaoFinanceiraResponse;
import br.edu.uniesp.sige.dto.request.EstornoPagamentoRequest;
import br.edu.uniesp.sige.exception.OperacaoNaoPermitidaException;
import br.edu.uniesp.sige.exception.RecursoNaoEncontradoException;
import br.edu.uniesp.sige.exception.RegraDeNegocioException;
import br.edu.uniesp.sige.model.Colaborador;
import br.edu.uniesp.sige.model.ColaboradorNaoAutorizadoException;
import br.edu.uniesp.sige.model.Pagamento;
import br.edu.uniesp.sige.model.Pedido;
import br.edu.uniesp.sige.model.Perfil;
import br.edu.uniesp.sige.repository.ColaboradorRepository;
import br.edu.uniesp.sige.repository.PedidoRepository;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PagamentoService {

    private final PedidoRepository pedidos;
    private final ColaboradorRepository colaboradores;

    public PagamentoService(PedidoRepository pedidos, ColaboradorRepository colaboradores) {
        this.pedidos = pedidos;
        this.colaboradores = colaboradores;
    }

    @Transactional
    public PagamentoResponse registrar(Long pedidoId, PagamentoRequest request) {
        Pedido pedido = pedido(pedidoId);
        Colaborador responsavel = responsavel(request.responsavelId());
        Pagamento pagamento = executar(() ->
                pedido.registrarPagamento(request.valor(), request.forma(), responsavel));
        pedidos.flush();
        return PagamentoResponse.de(pagamento);
    }

    public List<PagamentoResponse> historico(Long pedidoId) {
        return pedido(pedidoId).getPagamentos().stream()
                .map(PagamentoResponse::de)
                .toList();
    }

    public SituacaoFinanceiraResponse financeiro(Long pedidoId) {
        Pedido pedido = pedido(pedidoId);
        return new SituacaoFinanceiraResponse(
                pedido.total(),
                pedido.totalPago(),
                pedido.saldo(),
                pedido.saldo().signum() == 0);
    }

    @Transactional
    public PagamentoResponse estornar(
            Long pedidoId,
            Long pagamentoId,
            EstornoPagamentoRequest request) {
        Pedido pedido = pedido(pedidoId);
        Pagamento pagamento = pedido.getPagamentos().stream()
                .filter(item -> Objects.equals(item.getId(), pagamentoId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Pagamento do pedido", pagamentoId));
        Colaborador responsavel = responsavel(request.responsavelId());
        executar(() -> {
            pedido.estornarPagamento(pagamento, responsavel);
            return null;
        });
        pedidos.flush();
        return PagamentoResponse.de(pagamento);
    }

    private Pedido pedido(Long id) {
        return pedidos.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pedido", id));
    }

    private Colaborador responsavel(Long id) {
        Colaborador colaborador = colaboradores.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Colaborador", id));
        Perfil perfil = colaborador.getPerfil();
        if (!colaborador.isAtivo()
                || (perfil != Perfil.ADMINISTRACAO && perfil != Perfil.PROPRIETARIO)) {
            throw new OperacaoNaoPermitidaException(
                    "O responsável deve estar ativo e ter perfil de administração ou proprietário.");
        }
        return colaborador;
    }

    private static <T> T executar(Operacao<T> operacao) {
        try {
            return operacao.executar();
        } catch (ColaboradorNaoAutorizadoException e) {
            throw new OperacaoNaoPermitidaException(
                    "O responsável deve estar ativo e ter perfil de administração ou proprietário.");
        } catch (IllegalStateException e) {
            throw conflito(e);
        }
    }

    private static RegraDeNegocioException conflito(IllegalStateException e) {
        String codigo = switch (e.getMessage()) {
            case "Pagamento excede saldo" -> "PAGAMENTO_EXCEDE_SALDO";
            case "Pagamento já estornado" -> "PAGAMENTO_JA_ESTORNADO";
            case "Confirme o pedido primeiro" -> "PEDIDO_RASCUNHO";
            case "Pedido encerrado" -> "PEDIDO_ENCERRADO";
            default -> "ESTADO_INCOMPATIVEL";
        };
        return new RegraDeNegocioException(codigo, e.getMessage());
    }

    @FunctionalInterface
    private interface Operacao<T> {
        T executar();
    }
}
