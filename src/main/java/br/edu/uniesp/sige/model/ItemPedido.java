package br.edu.uniesp.sige.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Objects;

@Entity
@Table(name = "itempedidos")
public class ItemPedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(nullable = false)
    private Pedido pedido;

    @Column(nullable = false)
    private String produto;

    @Column(nullable = false)
    private int quantidade;

    @Column(nullable = false, length = 4000)
    private String especificacao;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal valorUnitario;

    protected ItemPedido() {
    }

    ItemPedido(Pedido pedido, String produto, int quantidade, String especificacao, BigDecimal valorUnitario) {
        this.pedido = Objects.requireNonNull(pedido);
        this.produto = Validacao.texto(produto);
        revisar(quantidade, especificacao, valorUnitario);
    }

    void revisar(int quantidade, String especificacao, BigDecimal valorUnitario) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade inválida");
        }
        String e = Validacao.texto(especificacao);
        BigDecimal v = Validacao.dinheiro(valorUnitario);
        this.quantidade = quantidade;
        this.especificacao = e;
        this.valorUnitario = v;
    }

    public BigDecimal subtotal() {
        return valorUnitario.multiply(BigDecimal.valueOf(quantidade));
    }

    public Long getId() {
        return id;
    }

    public String getProduto() {
        return produto;
    }

    public int getQuantidade() {
        return quantidade;
    }

    public String getEspecificacao() {
        return especificacao;
    }

    public BigDecimal getValorUnitario() {
        return valorUnitario;
    }
}
