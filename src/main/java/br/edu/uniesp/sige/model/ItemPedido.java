package br.edu.uniesp.sige.model;

import jakarta.persistence.*;
import java.time.*;
import java.math.*;
import java.util.*;

@Entity
@Table(name = "itempedidos")
public class ItemPedido {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    protected ItemPedido() {
    }

    public Long getId() {
        return id;
    }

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

    ItemPedido(Pedido pedido, String produto, int quantidade, String especificacao, BigDecimal valorUnitario) {
        this.pedido = Objects.requireNonNull(pedido);
        this.produto = Validacao.texto(produto);
        revisar(quantidade, especificacao, valorUnitario);
    }

    void revisar(int quantidade, String especificacao, BigDecimal valorUnitario) {
        if (quantidade <= 0)
            throw new IllegalArgumentException("Quantidade inválida");
        String e = Validacao.texto(especificacao);
        BigDecimal v = Validacao.dinheiro(valorUnitario);
        this.quantidade = quantidade;
        this.especificacao = e;
        this.valorUnitario = v;
    }

    public BigDecimal subtotal() {
        return valorUnitario.multiply(BigDecimal.valueOf(quantidade));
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
