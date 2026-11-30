package br.edu.uniesp.sige.model;
import jakarta.persistence.*;
import java.time.*;
import java.math.*;
import java.util.*;
@Entity
@Table(name = "materials")
public class Material {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    protected Material() {}
    public Long getId() { return id; }
    @Column(nullable=false) private String nome;
    @Column(nullable=false) private String unidade;
    public Material(String nome, String unidade) { this.nome=Validacao.texto(nome); this.unidade=Validacao.texto(unidade); }
    public void renomear(String nome) { this.nome=Validacao.texto(nome); }
    public String getNome() { return nome; }
    public String getUnidade() { return unidade; }
}
