package br.edu.uniesp.sige.dto;

import br.edu.uniesp.sige.model.Cliente;

public record ClienteResponse(Long id, String nome, String telefone, String email) {
    public static ClienteResponse de(Cliente cliente) {
        return new ClienteResponse(cliente.getId(), cliente.getNome(), cliente.getTelefone(), cliente.getEmail());
    }
}
