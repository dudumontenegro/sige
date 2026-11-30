package br.edu.uniesp.sige.model;
import jakarta.persistence.*;
import java.time.*;
import java.math.*;
import java.util.*;
@Entity
@Table(name = "clientes")
public class Cliente {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    protected Cliente() {}
    public Long getId() { return id; }
    @Column(nullable=false) private String nome;
    @Column(nullable=false) private String telefone;
    private String email;
    public Cliente(String nome, String telefone, String email) { atualizarContato(nome, telefone, email); }
    public void atualizarContato(String nome, String telefone, String email) { String n = Validacao.texto(nome); String t = Validacao.texto(telefone); this.nome=n; this.telefone=t; this.email=email; }
    public String getNome() { return nome; }
    public String getTelefone() { return telefone; }
    public String getEmail() { return email; }
}
