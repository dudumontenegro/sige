package br.edu.uniesp.sige.model;
import jakarta.persistence.*;
import java.time.*;
import java.math.*;
import java.util.*;
@Entity
@Table(name = "colaboradors")
public class Colaborador {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    protected Colaborador() {}
    public Long getId() { return id; }
    @Column(nullable=false) private String nome;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private Perfil perfil;
    @Column(nullable=false) private boolean ativo = true;
    public Colaborador(String nome, Perfil perfil) { this.nome=Validacao.texto(nome); this.perfil=Objects.requireNonNull(perfil); }
    public void alterarPerfil(Perfil perfil) { this.perfil=Objects.requireNonNull(perfil); }
    public void desativar() { ativo=false; }
    public void reativar() { ativo=true; }
    public String getNome() { return nome; }
    public Perfil getPerfil() { return perfil; }
    public boolean isAtivo() { return ativo; }
}
