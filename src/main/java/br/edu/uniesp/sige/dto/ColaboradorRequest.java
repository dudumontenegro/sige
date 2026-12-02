package br.edu.uniesp.sige.dto;

import br.edu.uniesp.sige.model.Perfil;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ColaboradorRequest(
        @NotBlank String nome,
        @NotNull Perfil perfil
) {}
