package br.edu.uniesp.sige.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "clientes")
public class Cliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false)
    private String telefone;

    private String email;

    protected Cliente() {
    }

    public Cliente(String nome, String telefone, String email) {
        atualizarContato(nome, telefone, email);
    }

    public void atualizarContato(String nome, String telefone, String email) {
        this.nome = Validacao.texto(nome);
        this.telefone = Validacao.texto(telefone);
        this.email = email == null || email.isBlank() ? null : email.trim();
    }

    public void renomear(String nome) {
        this.nome = Validacao.texto(nome);
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getTelefone() {
        return telefone;
    }

    public String getEmail() {
        return email;
    }
}
