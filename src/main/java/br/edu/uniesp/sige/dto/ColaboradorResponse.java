package br.edu.uniesp.sige.dto;

import br.edu.uniesp.sige.model.Colaborador;
import br.edu.uniesp.sige.model.Perfil;

public record ColaboradorResponse(Long id, String nome, Perfil perfil, boolean ativo) {
    public static ColaboradorResponse de(Colaborador colaborador) {
        return new ColaboradorResponse(colaborador.getId(), colaborador.getNome(), colaborador.getPerfil(), colaborador.isAtivo());
    }
}
