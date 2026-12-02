package br.edu.uniesp.sige.controller;

import br.edu.uniesp.sige.dto.request.AcaoProducaoRequest;
import br.edu.uniesp.sige.dto.request.ConferenciaMaterialRequest;
import br.edu.uniesp.sige.dto.request.NecessidadeMaterialRequest;
import br.edu.uniesp.sige.dto.response.NecessidadeMaterialResponse;
import br.edu.uniesp.sige.dto.response.PedidoProducaoResponse;
import br.edu.uniesp.sige.model.StatusPedido;
import br.edu.uniesp.sige.service.ProducaoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class ProducaoController {
    private final ProducaoService service;

    public ProducaoController(ProducaoService service) {
        this.service = service;
    }

    @PostMapping({"/pedidos/{id}/materiais", "/api/pedidos/{id}/materiais"})
    @ResponseStatus(HttpStatus.CREATED)
    public NecessidadeMaterialResponse adicionar(@PathVariable @Positive Long id,
            @RequestBody @Valid NecessidadeMaterialRequest request) {
        return service.adicionarMaterial(id, request);
    }

    @GetMapping({"/pedidos/{id}/materiais", "/api/pedidos/{id}/materiais"})
    public List<NecessidadeMaterialResponse> listarMateriais(@PathVariable @Positive Long id) {
        return service.listarMateriais(id);
    }

    @PatchMapping({"/pedidos/{id}/materiais/{necessidadeId}/conferir", "/api/pedidos/{id}/materiais/{necessidadeId}/conferir"})
    public NecessidadeMaterialResponse conferir(@PathVariable @Positive Long id,
            @PathVariable @Positive Long necessidadeId,
            @RequestBody @Valid ConferenciaMaterialRequest request) {
        return service.conferir(id, necessidadeId, request);
    }

    @PatchMapping({"/pedidos/{id}/producao/liberar", "/api/pedidos/{id}/producao/liberar"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void liberar(@PathVariable @Positive Long id,
            @RequestBody @Valid AcaoProducaoRequest request) {
        service.liberar(id, request.colaboradorId());
    }

    @PatchMapping({"/pedidos/{id}/producao/iniciar", "/api/pedidos/{id}/producao/iniciar"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void iniciar(@PathVariable @Positive Long id,
            @RequestBody @Valid AcaoProducaoRequest request) {
        service.iniciar(id, request.colaboradorId());
    }

    @PatchMapping({"/pedidos/{id}/producao/finalizar", "/api/pedidos/{id}/producao/finalizar"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void finalizar(@PathVariable @Positive Long id,
            @RequestBody @Valid AcaoProducaoRequest request) {
        service.finalizar(id, request.colaboradorId());
    }

    @GetMapping({"/producao/pedidos", "/api/producao/pedidos"})
    public List<PedidoProducaoResponse> listarPedidos(@RequestParam(required = false) StatusPedido status) {
        return service.listarPedidos(status);
    }
}
