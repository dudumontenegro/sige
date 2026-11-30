package br.edu.uniesp.sige.service;

import br.edu.uniesp.sige.dto.AcaoPedidoRequest;
import br.edu.uniesp.sige.dto.ItemPedidoRequest;
import br.edu.uniesp.sige.dto.PagamentoRequest;
import br.edu.uniesp.sige.dto.PedidoRequest;
import br.edu.uniesp.sige.dto.PedidoResponse;
import br.edu.uniesp.sige.dto.TotalResponse;
import br.edu.uniesp.sige.exception.RecursoNaoEncontradoException;
import br.edu.uniesp.sige.model.Cliente;
import br.edu.uniesp.sige.model.Colaborador;
import br.edu.uniesp.sige.model.ItemPedido;
import br.edu.uniesp.sige.model.Pedido;
import br.edu.uniesp.sige.model.StatusPedido;
import br.edu.uniesp.sige.repository.ClienteRepository;
import br.edu.uniesp.sige.repository.ColaboradorRepository;
import br.edu.uniesp.sige.repository.PedidoRepository;
import br.edu.uniesp.sige.repository.PedidoRepository.Filtros;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Casos de uso de encomendas. As regras ficam no agregado {@link Pedido};
 * o service carrega as entidades, delega e persiste dentro de uma transação.
 */
@Service
@Transactional
public class PedidoService {

    private final PedidoRepository pedidos;
    private final ClienteRepository clientes;
    private final ColaboradorRepository colaboradores;

    public PedidoService(PedidoRepository pedidos, ClienteRepository clientes, ColaboradorRepository colaboradores) {
        this.pedidos = pedidos;
        this.clientes = clientes;
        this.colaboradores = colaboradores;
    }

    public PedidoResponse cadastrar(PedidoRequest req) {
        Cliente cliente = clientes.findById(req.clienteId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cliente", req.clienteId()));
        Pedido pedido = new Pedido(cliente, colaborador(req.atendenteId()), req.canal(), req.prazoEntrega());
        if (req.itens() != null) {
            req.itens().forEach(i -> adicionar(pedido, i));
        }
        return PedidoResponse.de(pedidos.save(pedido));
    }

    @Transactional(readOnly = true)
    public PedidoResponse buscar(Long id) {
        return PedidoResponse.de(pedido(id));
    }

    @Transactional(readOnly = true)
    public List<PedidoResponse> listar(StatusPedido status, Long clienteId, LocalDate prazoDe, LocalDate prazoAte, Boolean atrasado) {
        Specification<Pedido> filtro = Specification.allOf(
                Filtros.status(status),
                Filtros.cliente(clienteId),
                Filtros.prazoDe(prazoDe),
                Filtros.prazoAte(prazoAte),
                Filtros.atrasado(atrasado, LocalDate.now()));
        return pedidos.findAll(filtro, Sort.by("prazoEntrega", "id")).stream()
                .map(PedidoResponse::de)
                .toList();
    }

    public PedidoResponse adicionarItem(Long pedidoId, ItemPedidoRequest req) {
        Pedido pedido = pedido(pedidoId);
        adicionar(pedido, req);
        return salvar(pedido);
    }

    public PedidoResponse removerItem(Long pedidoId, Long itemId) {
        Pedido pedido = pedido(pedidoId);
        ItemPedido item = pedido.getItens().stream()
                .filter(i -> Objects.equals(i.getId(), itemId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Item", itemId));
        pedido.removerItem(item);
        return salvar(pedido);
    }

    @Transactional(readOnly = true)
    public TotalResponse calcularTotal(Long id) {
        Pedido p = pedido(id);
        return new TotalResponse(p.getId(), p.getItens().size(), p.total(), p.totalPago(), p.saldo());
    }

    public PedidoResponse confirmar(Long id) {
        Pedido pedido = pedido(id);
        pedido.confirmar();
        return salvar(pedido);
    }

    public PedidoResponse cancelar(Long id, AcaoPedidoRequest req) {
        Pedido pedido = pedido(id);
        pedido.cancelar(req.motivo(), colaborador(req.colaboradorId()));
        return salvar(pedido);
    }

    /** Entrega exige pedido PRONTO, saldo zerado, materiais conferidos e nenhuma alteração pendente. */
    public PedidoResponse entregar(Long id, AcaoPedidoRequest req) {
        Pedido pedido = pedido(id);
        pedido.entregar(colaborador(req.colaboradorId()));
        return salvar(pedido);
    }

    // --- Etapas operacionais e financeiras que antecedem a entrega ---

    public PedidoResponse concluirConferencia(Long id, AcaoPedidoRequest req) {
        Pedido pedido = pedido(id);
        pedido.concluirConferencia(colaborador(req.colaboradorId()));
        return salvar(pedido);
    }

    public PedidoResponse iniciarProducao(Long id, AcaoPedidoRequest req) {
        Pedido pedido = pedido(id);
        pedido.iniciarProducao(colaborador(req.colaboradorId()));
        return salvar(pedido);
    }

    public PedidoResponse finalizarProducao(Long id, AcaoPedidoRequest req) {
        Pedido pedido = pedido(id);
        pedido.finalizarProducao(colaborador(req.colaboradorId()));
        return salvar(pedido);
    }

    public PedidoResponse registrarPagamento(Long id, PagamentoRequest req) {
        Pedido pedido = pedido(id);
        pedido.registrarPagamento(req.valor(), req.forma(), colaborador(req.colaboradorId()));
        return salvar(pedido);
    }

    private static void adicionar(Pedido pedido, ItemPedidoRequest i) {
        pedido.adicionarItem(i.produto(), i.quantidade(), i.especificacao(), i.valorUnitario());
    }

    /** saveAndFlush garante IDs gerados para itens novos antes de montar a resposta. */
    private PedidoResponse salvar(Pedido pedido) {
        return PedidoResponse.de(pedidos.saveAndFlush(pedido));
    }

    private Pedido pedido(Long id) {
        return pedidos.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Pedido", id));
    }

    private Colaborador colaborador(Long id) {
        return colaboradores.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Colaborador", id));
    }
}
