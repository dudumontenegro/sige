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
@Transactional // rollback automático em caso de exceção, commit no final do método
public class PedidoService { // não quis usar @Autowired pq só tem um construtor

    private final PedidoRepository pedidos; // injeção de dependência via construtor, não precisa de @Autowired
    private final ClienteRepository clientes;
    private final ColaboradorRepository colaboradores;

    public PedidoService(PedidoRepository pedidos, ClienteRepository clientes, ColaboradorRepository colaboradores) {
        this.pedidos = pedidos;
        this.clientes = clientes;
        this.colaboradores = colaboradores;
    }

    public PedidoResponse cadastrar(PedidoRequest req) {  // metodo cadastrar um pedido
        Cliente cliente = clientes.findById(req.clienteId()) // busca o cliente pelo id, se não encontrar lança exceção
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cliente", req.clienteId()));
        Pedido pedido = new Pedido(cliente, colaborador(req.atendenteId()), req.canal(), req.prazoEntrega()); // campos
        if (req.itens() != null) { // verifica se a lista de itens não é nula, se não for, adiciona os itens ao pedido
            req.itens().forEach(i -> adicionar(pedido, i)); // laço for onde para cada item da lista de itens, chama o método adicionar que adiciona o item ao pedido
        }
        return PedidoResponse.de(pedidos.save(pedido));
    }

    @Transactional(readOnly = true) // não precisa de lock de escrita, apenas leitura
    public PedidoResponse buscar(Long id) { // faz a busca do pedido pelo id, se não encontrar lança exceção
        return PedidoResponse.de(pedido(id)); // DRY - Don't Repeat Yourself, não repete o código de busca do pedido, chama o método pedido(id) que faz a busca e lança exceção se não encontrar
    }

    @Transactional(readOnly = true)
    public List<PedidoResponse> listar(StatusPedido status, Long clienteId, LocalDate prazoDe, LocalDate prazoAte, Boolean atrasado) {
        Specification<Pedido> filtro = Specification.allOf( // metodo do jpa qu eme permite combinar v'rios filtros dinamicos, invés de criar vários métodos no repository
                Filtros.status(status), // PARAMETROS OPICIONAIS 
                Filtros.cliente(clienteId),
                Filtros.prazoDe(prazoDe),
                Filtros.prazoAte(prazoAte),
                Filtros.atrasado(atrasado, LocalDate.now()));
        return pedidos.findAll(filtro, Sort.by("prazoEntrega", "id")).stream() // ordenação
                .map(PedidoResponse::de) // refatoração do código, para cada pedido encontrado, chama o método de da classe PedidoResponse que transforma o pedido em um DTO de resposta
                .toList();
    }

    public PedidoResponse adicionarItem(Long pedidoId, ItemPedidoRequest req) { // adiciona um item a um pedido que já existe
        Pedido pedido = pedido(pedidoId);
        adicionar(pedido, req);
        return salvar(pedido);
    }

    public PedidoResponse removerItem(Long pedidoId, Long itemId) { // remove um item de um pedido que já existe
        Pedido pedido = pedido(pedidoId);
        ItemPedido item = pedido.getItens().stream()
                .filter(i -> Objects.equals(i.getId(), itemId)) // filtra a lista de itens do pedido, e retorna o item que tem o id igual ao itemId passado como parâmetro
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Item", itemId));
        pedido.removerItem(item);
        return salvar(pedido);
    }

    @Transactional(readOnly = true)
    public TotalResponse calcularTotal(Long id) { // calcula o total do pedido, total pago e saldo do pedido, resumo do pedido
        Pedido p = pedido(id);
        return new TotalResponse(p.getId(), p.getItens().size(), p.total(), p.totalPago(), p.saldo());
    }

    public PedidoResponse confirmar(Long id) { // confirma o pedido, setta o status do pedido para CONFIRMADO, e não permite mais alterações no pedido
        Pedido pedido = pedido(id);
        pedido.confirmar();
        return salvar(pedido);
    }

    public PedidoResponse cancelar(Long id, AcaoPedidoRequest req) { // cancela o pedido, setta o status do pedido para CANCELADO, e não permite mais alterações no pedido
        Pedido pedido = pedido(id);
        pedido.cancelar(req.motivo(), colaborador(req.colaboradorId()));
        return salvar(pedido);
    }

    /** Entrega exige pedido PRONTO, saldo zerado, materiais conferidos e nenhuma alteração pendente. */
    public PedidoResponse entregar(Long id, AcaoPedidoRequest req) { // realiza a entrega do pedido, setta o status do pedido para ENTREGUE, e não permite mais alterações no pedido
        Pedido pedido = pedido(id);
        pedido.entregar(colaborador(req.colaboradorId()));
        return salvar(pedido);
    }

    // --- Etapas operacionais e financeiras que antecedem a entrega ---

    public PedidoResponse concluirConferencia(Long id, AcaoPedidoRequest req) { // identifica quem realizou a conferencia, marca materiais como conferidos e altera o status do pedido para CONFERENCIA_MATERIAIS
        Pedido pedido = pedido(id);
        pedido.concluirConferencia(colaborador(req.colaboradorId()));
        return salvar(pedido);
    }

    public PedidoResponse iniciarProducao(Long id, AcaoPedidoRequest req) { // inicia a produção do pedido e altera o status do pedido para PRODUCAO, exige que esteja com o status do pedido em CONFIRMADO
        Pedido pedido = pedido(id);
        pedido.iniciarProducao(colaborador(req.colaboradorId()));
        return salvar(pedido);
    }

    public PedidoResponse finalizarProducao(Long id, AcaoPedidoRequest req) { // finaliza o produto e altera o status do pedido para PRONTO, exige que esteja com o status do pedido em PRODUCAO
        Pedido pedido = pedido(id);
        pedido.finalizarProducao(colaborador(req.colaboradorId()));
        return salvar(pedido);
    }

    public PedidoResponse registrarPagamento(Long id, PagamentoRequest req) { // registra um pagamento do pedido, exige que esteja com o status do pedido em CONFIRMADO, PRODUCAO ou PRONTO
        Pedido pedido = pedido(id);
        pedido.registrarPagamento(req.valor(), req.forma(), colaborador(req.colaboradorId()));
        return salvar(pedido);
    }

    private static void adicionar(Pedido pedido, ItemPedidoRequest i) { // adiciona um item ao pedido, passando o produto, quantidade, especificação e valor unitário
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
