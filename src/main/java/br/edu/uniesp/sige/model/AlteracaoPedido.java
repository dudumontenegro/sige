package br.edu.uniesp.sige.model;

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
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "alteracaopedidos")
public class AlteracaoPedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(nullable = false)
    private Pedido pedido;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(nullable = false)
    private ItemPedido item;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(nullable = false)
    private Colaborador solicitante;

    @ManyToOne(fetch = FetchType.LAZY)
    private Colaborador avaliador;

    @ManyToOne(fetch = FetchType.LAZY)
    private Colaborador ciente;

    @Column(nullable = false, length = 4000)
    private String especificacaoAnterior;

    @Column(nullable = false, length = 4000)
    private String novaEspecificacao;

    @Column(nullable = false)
    private int quantidadeAnterior;

    @Column(nullable = false)
    private int novaQuantidade;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal valorAnterior;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal novoValor;

    @Column(nullable = false)
    private LocalDate prazoAnterior;

    @Column(nullable = false)
    private LocalDate novoPrazo;

    @Column(nullable = false)
    private LocalDateTime solicitadaEm;

    private LocalDateTime avaliadaEm;

    private LocalDateTime cienciaEm;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusAlteracao status = StatusAlteracao.PENDENTE;

    protected AlteracaoPedido() {
    }

    AlteracaoPedido(Pedido pedido, ItemPedido item, Colaborador solicitante, String especificacao,
            int quantidade, BigDecimal valor, LocalDate prazo) {
        this.pedido = pedido;
        this.item = item;
        this.solicitante = Objects.requireNonNull(solicitante);
        especificacaoAnterior = item.getEspecificacao();
        quantidadeAnterior = item.getQuantidade();
        valorAnterior = item.getValorUnitario();
        prazoAnterior = pedido.getPrazoEntrega();
        novaEspecificacao = Validacao.texto(especificacao);
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade inválida");
        }
        novaQuantidade = quantidade;
        novoValor = Validacao.dinheiro(valor);
        novoPrazo = Objects.requireNonNull(prazo);
        solicitadaEm = LocalDateTime.now();
    }

    void aprovar(Colaborador avaliador) {
        avaliar(avaliador, StatusAlteracao.APROVADA);
    }

    void rejeitar(Colaborador avaliador) {
        avaliar(avaliador, StatusAlteracao.REJEITADA);
    }

    private void avaliar(Colaborador avaliador, StatusAlteracao status) {
        Validacao.exigir(this.status == StatusAlteracao.PENDENTE, "Alteração já avaliada");
        this.avaliador = Objects.requireNonNull(avaliador);
        this.status = status;
        avaliadaEm = LocalDateTime.now();
    }

    void registrarCiencia(Colaborador colaborador) {
        Validacao.exigir(status == StatusAlteracao.APROVADA && cienciaEm == null, "Ciência inválida");
        ciente = Objects.requireNonNull(colaborador);
        cienciaEm = LocalDateTime.now();
    }

    public boolean temCiencia() {
        return cienciaEm != null;
    }

    public Long getId() {
        return id;
    }

    public Pedido getPedido() {
        return pedido;
    }

    public ItemPedido getItem() {
        return item;
    }

    public Colaborador getSolicitante() {
        return solicitante;
    }

    public Colaborador getAvaliador() {
        return avaliador;
    }

    public Colaborador getCiente() {
        return ciente;
    }

    public String getEspecificacaoAnterior() {
        return especificacaoAnterior;
    }

    public int getQuantidadeAnterior() {
        return quantidadeAnterior;
    }

    public BigDecimal getValorAnterior() {
        return valorAnterior;
    }

    public LocalDate getPrazoAnterior() {
        return prazoAnterior;
    }

    public LocalDateTime getSolicitadaEm() {
        return solicitadaEm;
    }

    public LocalDateTime getAvaliadaEm() {
        return avaliadaEm;
    }

    public LocalDateTime getCienciaEm() {
        return cienciaEm;
    }

    public String getNovaEspecificacao() {
        return novaEspecificacao;
    }

    public int getNovaQuantidade() {
        return novaQuantidade;
    }

    public BigDecimal getNovoValor() {
        return novoValor;
    }

    public LocalDate getNovoPrazo() {
        return novoPrazo;
    }

    public StatusAlteracao getStatus() {
        return status;
    }
}
