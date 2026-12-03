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
import java.math.RoundingMode;
import java.util.Objects;

@Entity
@Table(name = "necessidadematerials")
public class NecessidadeMaterial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(nullable = false)
    private Pedido pedido;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(nullable = false)
    private Material material;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal quantidade;

    @Column(nullable = false)
    private boolean disponivel;

    protected NecessidadeMaterial() {
    }

    NecessidadeMaterial(Pedido pedido, Material material, BigDecimal quantidade) {
        this.pedido = Objects.requireNonNull(pedido);
        this.material = Objects.requireNonNull(material);
        if (quantidade == null || quantidade.signum() <= 0) {
            throw new IllegalArgumentException("Quantidade inválida");
        }
        this.quantidade = quantidade.setScale(3, RoundingMode.UNNECESSARY);
    }

    void conferir(boolean disponivel) {
        this.disponivel = disponivel;
    }

    public Long getId() {
        return id;
    }

    public Material getMaterial() {
        return material;
    }

    public BigDecimal getQuantidade() {
        return quantidade;
    }

    public boolean isDisponivel() {
        return disponivel;
    }
}
