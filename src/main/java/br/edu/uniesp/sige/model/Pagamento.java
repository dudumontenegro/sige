package br.edu.uniesp.sige.model;
import jakarta.persistence.*;
import java.time.*;
import java.math.*;
import java.util.*;
@Entity
@Table(name = "pagamentos")
public class Pagamento {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    protected Pagamento() {}
    public Long getId() { return id; }
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(nullable=false) private Pedido pedido;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(nullable=false) private Colaborador responsavel;
    @Column(nullable=false, precision=14, scale=2) private BigDecimal valor;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private FormaPagamento forma;
    @Column(nullable=false) private LocalDateTime registradoEm;
    private LocalDateTime estornadoEm;
    Pagamento(Pedido pedido, Colaborador responsavel, BigDecimal valor, FormaPagamento forma) {
        this.pedido=Objects.requireNonNull(pedido); this.responsavel=Objects.requireNonNull(responsavel); this.valor=Validacao.dinheiro(valor);
        if(this.valor.signum()==0) throw new IllegalArgumentException("Pagamento deve ser positivo"); this.forma=Objects.requireNonNull(forma); registradoEm=LocalDateTime.now();
    }
    void estornar() { Validacao.exigir(estornadoEm==null,"Pagamento já estornado"); estornadoEm=LocalDateTime.now(); }
    public BigDecimal getValor() { return valor; }
    public boolean isEstornado() { return estornadoEm!=null; }
    public FormaPagamento getForma() { return forma; }
}
