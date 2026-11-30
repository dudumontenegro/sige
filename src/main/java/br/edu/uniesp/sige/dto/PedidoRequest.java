package br.edu.uniesp.sige.dto;

import br.edu.uniesp.sige.model.Canal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

public record PedidoRequest(
        @NotNull Long clienteId,
        @NotNull Long atendenteId,
        @NotNull Canal canal,
        @NotNull @FutureOrPresent LocalDate prazoEntrega,
        List<@Valid ItemPedidoRequest> itens) {}
