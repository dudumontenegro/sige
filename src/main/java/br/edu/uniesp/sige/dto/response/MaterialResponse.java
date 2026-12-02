package br.edu.uniesp.sige.dto.response;

import br.edu.uniesp.sige.model.Material;

public record MaterialResponse(Long id, String nome, String unidade) {
    public static MaterialResponse de(Material material) {
        return new MaterialResponse(material.getId(), material.getNome(), material.getUnidade());
    }
}
