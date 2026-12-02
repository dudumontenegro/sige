package br.edu.uniesp.sige.dto.response;

import br.edu.uniesp.sige.model.NecessidadeMaterial;
import java.math.BigDecimal;

public record NecessidadeMaterialResponse(Long id, Long materialId, BigDecimal quantidade, boolean disponivel) {
    public static NecessidadeMaterialResponse de(NecessidadeMaterial necessidade) {
        return new NecessidadeMaterialResponse(necessidade.getId(), necessidade.getMaterial().getId(),
                necessidade.getQuantidade(), necessidade.isDisponivel());
    }
}
