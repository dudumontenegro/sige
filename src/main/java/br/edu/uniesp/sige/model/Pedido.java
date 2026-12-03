package br.edu.uniesp.sige.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "pedidos")
public class Pedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long versao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(nullable = false)
    private Cliente cliente;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(nullable = false)
    private Colaborador atendente;

    @ManyToOne(fetch = FetchType.LAZY)
    private Colaborador produtor;

    @ManyToOne(fetch = FetchType.LAZY)
    private Colaborador entregador;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Canal canal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusPedido status = StatusPedido.RASCUNHO;

    @Column(nullable = false)
    private LocalDateTime criadoEm = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDate prazoEntrega;

    private LocalDateTime entregueEm;

    private String motivoCancelamento;

    @Column(nullable = false)
    private boolean materiaisConferidos;

    @Column(nullable = false)
    private long revisao;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ItemPedido> itens = new ArrayList<>();

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL)
    private List<Pagamento> pagamentos = new ArrayList<>();

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL)
    private List<AlteracaoPedido> alteracoes = new ArrayList<>();

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<NecessidadeMaterial> materiais = new ArrayList<>();

    protected Pedido() {
    }

    public Pedido(Cliente cliente, Colaborador atendente, Canal canal, LocalDate prazoEntrega) {
        this.cliente = Objects.requireNonNull(cliente);
        autor(atendente, Perfil.ATENDIMENTO);
        this.atendente = atendente;
        this.canal = Objects.requireNonNull(canal);
        validarPrazo(prazoEntrega);
        this.prazoEntrega = prazoEntrega;
    }

    private void tocar() {
        revisao++;
    }

    private static void autor(Colaborador c, Perfil... perfis) {
        Objects.requireNonNull(c);
        if (!(c.isAtivo() && (c.getPerfil() == Perfil.PROPRIETARIO || Arrays.asList(perfis).contains(c.getPerfil()))))
            throw new ColaboradorNaoAutorizadoException();
    }

    private static void validarPrazo(LocalDate prazo) {
        if (prazo == null || prazo.isBefore(LocalDate.now()))
            throw new IllegalArgumentException("Prazo inválido");
    }

    private void aberto() {
        Validacao.exigir(status != StatusPedido.ENTREGUE && status != StatusPedido.CANCELADO, "Pedido encerrado");
    }

    private void semAlteracoesPendentes() {
        Validacao.exigir(
                alteracoes.stream()
                        .noneMatch(a -> a.getStatus() == StatusAlteracao.PENDENTE
                                || (a.getStatus() == StatusAlteracao.APROVADA && !a.temCiencia())),
                "Alteração pendente de avaliação ou ciência");
    }

    public ItemPedido adicionarItem(String produto, int quantidade, String especificacao, BigDecimal valor) {
        Validacao.exigir(status == StatusPedido.RASCUNHO, "Somente no rascunho");
        ItemPedido i = new ItemPedido(this, produto, quantidade, especificacao, valor);
        itens.add(i);
        materiaisConferidos = false;
        tocar();
        return i;
    }

    public void removerItem(ItemPedido item) {
        Validacao.exigir(status == StatusPedido.RASCUNHO, "Somente no rascunho");
        Validacao.exigir(itens.remove(item), "Item não pertence ao pedido");
        materiaisConferidos = false;
        tocar();
    }

    public void confirmar() {
        Validacao.exigir(status == StatusPedido.RASCUNHO && !itens.isEmpty(), "Pedido sem itens ou já confirmado");
        validarPrazo(prazoEntrega);
        status = StatusPedido.CONFIRMADO;
        tocar();
    }

    public AlteracaoPedido solicitarAlteracao(ItemPedido item, Colaborador solicitante, String especificacao,
            int quantidade, BigDecimal valor, LocalDate prazo) {
        autor(solicitante, Perfil.ATENDIMENTO);
        Validacao.exigir(status == StatusPedido.CONFIRMADO || status == StatusPedido.EM_PRODUCAO
                || status == StatusPedido.PRONTO, "Pedido não elegível");
        Validacao.exigir(itens.contains(item), "Item não pertence ao pedido");
        semAlteracoesPendentes();
        validarPrazo(prazo);
        AlteracaoPedido a = new AlteracaoPedido(this, item, solicitante, especificacao, quantidade, valor, prazo);
        alteracoes.add(a);
        tocar();
        return a;
    }

    public void aprovarAlteracao(AlteracaoPedido a, Colaborador avaliador) {
        aberto();
        autor(avaliador, Perfil.ADMINISTRACAO);
        Validacao.exigir(alteracoes.contains(a) && a.getStatus() == StatusAlteracao.PENDENTE, "Alteração inválida");
        Validacao.exigir(!a.getNovoPrazo().isBefore(LocalDate.now()),
                "Prazo da alteração vencido; solicite nova alteração");
        BigDecimal totalNovo = total().subtract(a.getItem().subtotal())
                .add(a.getNovoValor().multiply(BigDecimal.valueOf(a.getNovaQuantidade())));
        Validacao.exigir(totalNovo.compareTo(totalPago()) >= 0, "Estorne excedente antes de aprovar");
        a.aprovar(avaliador);
        a.getItem().revisar(a.getNovaQuantidade(), a.getNovaEspecificacao(), a.getNovoValor());
        prazoEntrega = a.getNovoPrazo();
        materiaisConferidos = false;
        materiais.forEach(n -> n.conferir(false));
        status = StatusPedido.CONFIRMADO;
        tocar();
    }

    public void rejeitarAlteracao(AlteracaoPedido a, Colaborador avaliador) {
        aberto();
        autor(avaliador, Perfil.ADMINISTRACAO);
        Validacao.exigir(alteracoes.contains(a), "Alteração inválida");
        a.rejeitar(avaliador);
        tocar();
    }

    public void registrarCiencia(AlteracaoPedido a, Colaborador colaborador) {
        aberto();
        autor(colaborador, Perfil.PRODUCAO);
        Validacao.exigir(alteracoes.contains(a), "Alteração inválida");
        a.registrarCiencia(colaborador);
        tocar();
    }

    public NecessidadeMaterial adicionarMaterial(Material material, BigDecimal quantidade) {
        aberto();
        Validacao.exigir(status == StatusPedido.RASCUNHO || status == StatusPedido.CONFIRMADO,
                "Material fora da preparação");
        NecessidadeMaterial n = new NecessidadeMaterial(this, material, quantidade);
        materiais.add(n);
        materiaisConferidos = false;
        tocar();
        return n;
    }

    public void removerMaterial(NecessidadeMaterial n) {
        Validacao.exigir(status == StatusPedido.RASCUNHO || status == StatusPedido.CONFIRMADO,
                "Material fora da preparação");
        Validacao.exigir(materiais.remove(n), "Material não pertence ao pedido");
        materiaisConferidos = false;
        tocar();
    }

    public void conferirMaterial(NecessidadeMaterial n, boolean disponivel, Colaborador colaborador) {
        aberto();
        autor(colaborador, Perfil.PRODUCAO);
        Validacao.exigir(materiais.contains(n), "Material não pertence ao pedido");
        n.conferir(disponivel);
        materiaisConferidos = false;
        tocar();
    }

    public void concluirConferencia(Colaborador colaborador) {
        aberto();
        autor(colaborador, Perfil.PRODUCAO);
        Validacao.exigir(materiais.stream().allMatch(NecessidadeMaterial::isDisponivel), "Há materiais indisponíveis");
        materiaisConferidos = true;
        tocar();
    }

    public void iniciarProducao(Colaborador colaborador) {
        autor(colaborador, Perfil.PRODUCAO);
        Validacao.exigir(status == StatusPedido.CONFIRMADO && materiaisConferidos, "Pedido não liberado");
        semAlteracoesPendentes();
        produtor = colaborador;
        status = StatusPedido.EM_PRODUCAO;
        tocar();
    }

    public void finalizarProducao(Colaborador colaborador) {
        autor(colaborador, Perfil.PRODUCAO);
        Validacao.exigir(status == StatusPedido.EM_PRODUCAO && materiaisConferidos, "Produção não liberada");
        semAlteracoesPendentes();
        status = StatusPedido.PRONTO;
        tocar();
    }

    public Pagamento registrarPagamento(BigDecimal valor, FormaPagamento forma, Colaborador responsavel) {
        aberto();
        autor(responsavel, Perfil.ADMINISTRACAO);
        Validacao.exigir(status != StatusPedido.RASCUNHO, "Confirme o pedido primeiro");
        BigDecimal v = Validacao.dinheiro(valor);
        Validacao.exigir(v.compareTo(saldo()) <= 0, "Pagamento excede saldo");
        Pagamento p = new Pagamento(this, responsavel, v, forma);
        pagamentos.add(p);
        tocar();
        return p;
    }

    public void estornarPagamento(Pagamento p, Colaborador responsavel) {
        aberto();
        autor(responsavel, Perfil.ADMINISTRACAO);
        Validacao.exigir(pagamentos.contains(p), "Pagamento não pertence ao pedido");
        p.estornar();
        tocar();
    }

    public void entregar(Colaborador colaborador) {
        autor(colaborador, Perfil.ENTREGA);
        Validacao.exigir(status == StatusPedido.PRONTO && saldo().signum() == 0 && materiaisConferidos,
                "Pedido não liberado para entrega");
        semAlteracoesPendentes();
        entregador = colaborador;
        entregueEm = LocalDateTime.now();
        status = StatusPedido.ENTREGUE;
        tocar();
    }

    public void cancelar(String motivo, Colaborador colaborador) {
        aberto();
        autor(colaborador, Perfil.ADMINISTRACAO);
        Validacao.exigir(totalPago().signum() == 0, "Estorne pagamentos antes de cancelar");
        motivoCancelamento = Validacao.texto(motivo);
        status = StatusPedido.CANCELADO;
        tocar();
    }

    public BigDecimal total() {
        return itens.stream().map(ItemPedido::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalPago() {
        return pagamentos.stream().filter(p -> !p.isEstornado()).map(Pagamento::getValor).reduce(BigDecimal.ZERO,
                BigDecimal::add);
    }

    public BigDecimal saldo() {
        return total().subtract(totalPago());
    }

    public boolean estaAtrasado(LocalDate hoje) {
        return status != StatusPedido.ENTREGUE && status != StatusPedido.CANCELADO && prazoEntrega.isBefore(hoje);
    }

    public Long getId() {
        return id;
    }

    public StatusPedido getStatus() {
        return status;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public Colaborador getAtendente() {
        return atendente;
    }

    public Colaborador getProdutor() {
        return produtor;
    }

    public Colaborador getEntregador() {
        return entregador;
    }

    public Canal getCanal() {
        return canal;
    }

    public LocalDateTime getCriadoEm() {
        return criadoEm;
    }

    public LocalDateTime getEntregueEm() {
        return entregueEm;
    }

    public String getMotivoCancelamento() {
        return motivoCancelamento;
    }

    public boolean isMateriaisConferidos() {
        return materiaisConferidos;
    }

    public long getRevisao() {
        return revisao;
    }

    public LocalDate getPrazoEntrega() {
        return prazoEntrega;
    }

    public List<ItemPedido> getItens() {
        return List.copyOf(itens);
    }

    public List<Pagamento> getPagamentos() {
        return List.copyOf(pagamentos);
    }

    public List<AlteracaoPedido> getAlteracoes() {
        return List.copyOf(alteracoes);
    }

    public List<NecessidadeMaterial> getMateriais() {
        return List.copyOf(materiais);
    }
}
