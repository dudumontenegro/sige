package br.edu.uniesp.sige.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CadastroMaterialRequest(
        @NotBlank @Size(max = 255) String nome,
        @NotBlank @Size(max = 255) String unidade) {}
