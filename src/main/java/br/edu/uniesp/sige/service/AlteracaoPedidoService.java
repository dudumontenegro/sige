package br.edu.uniesp.sige.service;

import br.edu.uniesp.sige.dto.AlteracaoPedidoResponse;
import br.edu.uniesp.sige.dto.AvaliacaoAlteracaoRequest;
import br.edu.uniesp.sige.dto.SolicitarAlteracaoRequest;
import br.edu.uniesp.sige.exception.RecursoNaoEncontradoException;
import br.edu.uniesp.sige.model.AlteracaoPedido;
import br.edu.uniesp.sige.model.Colaborador;
import br.edu.uniesp.sige.model.ItemPedido;
import br.edu.uniesp.sige.model.Pedido;
import br.edu.uniesp.sige.repository.ColaboradorRepository;
import br.edu.uniesp.sige.repository.PedidoRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Casos de uso de alterações de encomenda. A alteração pertence ao agregado {@link Pedido}:
 * item e alteração são sempre buscados dentro do pedido informado, e as regras
 * (perfil, elegibilidade, pendências, total x recebido) ficam no domínio.
 */
@Service
@Transactional
public class AlteracaoPedidoService {

    private final PedidoRepository pedidos;
    private final ColaboradorRepository colaboradores;

    public AlteracaoPedidoService(PedidoRepository pedidos, ColaboradorRepository colaboradores) {
        this.pedidos = pedidos;
        this.colaboradores = colaboradores;
    }

    public AlteracaoPedidoResponse solicitar(Long pedidoId, SolicitarAlteracaoRequest req) {
        Pedido pedido = pedido(pedidoId);
        ItemPedido item = pedido.getItens().stream()
                .filter(i -> Objects.equals(i.getId(), req.itemId()))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Item", req.itemId()));
        AlteracaoPedido alteracao = pedido.solicitarAlteracao(item, colaborador(req.solicitanteId()),
                req.novaEspecificacao(), req.novaQuantidade(), req.novoValor(), req.novoPrazo());
        // O pedido já é gerenciado: o flush persiste a alteração em cascata (gerando o ID)
        // e confere a @Version, convertendo concorrência em OptimisticLockingFailureException.
        pedidos.flush();
        return AlteracaoPedidoResponse.de(alteracao);
    }

    @Transactional(readOnly = true)
    public List<AlteracaoPedidoResponse> historico(Long pedidoId) {
        return pedido(pedidoId).getAlteracoes().stream()
                .sorted(Comparator.comparing(AlteracaoPedido::getSolicitadaEm).thenComparing(AlteracaoPedido::getId))
                .map(AlteracaoPedidoResponse::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public AlteracaoPedidoResponse detalhar(Long pedidoId, Long alteracaoId) {
        return AlteracaoPedidoResponse.de(alteracao(pedido(pedidoId), alteracaoId));
    }

    /** Aprova: revisa o item e o prazo, volta o pedido para CONFIRMADO e invalida a conferência de materiais. */
    public AlteracaoPedidoResponse aprovar(Long pedidoId, Long alteracaoId, AvaliacaoAlteracaoRequest req) {
        return executar(pedidoId, alteracaoId, req, Pedido::aprovarAlteracao);
    }

    public AlteracaoPedidoResponse rejeitar(Long pedidoId, Long alteracaoId, AvaliacaoAlteracaoRequest req) {
        return executar(pedidoId, alteracaoId, req, Pedido::rejeitarAlteracao);
    }

    /** Ciência da produção sobre alteração já aprovada; não aprova nem altera o item. */
    public AlteracaoPedidoResponse registrarCiencia(Long pedidoId, Long alteracaoId, AvaliacaoAlteracaoRequest req) {
        return executar(pedidoId, alteracaoId, req, Pedido::registrarCiencia);
    }

    private interface Acao {
        void aplicar(Pedido pedido, AlteracaoPedido alteracao, Colaborador colaborador);
    }

    private AlteracaoPedidoResponse executar(Long pedidoId, Long alteracaoId, AvaliacaoAlteracaoRequest req, Acao acao) {
        Pedido pedido = pedido(pedidoId);
        AlteracaoPedido alteracao = alteracao(pedido, alteracaoId);
        acao.aplicar(pedido, alteracao, colaborador(req.colaboradorId()));
        pedidos.flush();
        return AlteracaoPedidoResponse.de(alteracao);
    }

    private static AlteracaoPedido alteracao(Pedido pedido, Long alteracaoId) {
        return pedido.getAlteracoes().stream()
                .filter(a -> Objects.equals(a.getId(), alteracaoId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Alteração", alteracaoId));
    }

    private Pedido pedido(Long id) {
        return pedidos.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Pedido", id));
    }

    private Colaborador colaborador(Long id) {
        return colaboradores.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Colaborador", id));
    }
}
