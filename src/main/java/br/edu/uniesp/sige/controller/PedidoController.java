package br.edu.uniesp.sige.controller;

import br.edu.uniesp.sige.dto.AcaoPedidoRequest;
import br.edu.uniesp.sige.dto.ItemPedidoRequest;
import br.edu.uniesp.sige.dto.PagamentoRequest;
import br.edu.uniesp.sige.dto.PedidoRequest;
import br.edu.uniesp.sige.dto.PedidoResponse;
import br.edu.uniesp.sige.dto.TotalResponse;
import br.edu.uniesp.sige.model.StatusPedido;
import br.edu.uniesp.sige.service.PedidoService;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pedidos")
public class PedidoController {

    private final PedidoService service;

    public PedidoController(PedidoService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<PedidoResponse> cadastrar(@RequestBody @Valid PedidoRequest req) {
        PedidoResponse criado = service.cadastrar(req);
        return ResponseEntity.created(URI.create("/api/pedidos/" + criado.id())).body(criado);
    }

    @GetMapping
    public List<PedidoResponse> listar(
            @RequestParam(required = false) StatusPedido status,
            @RequestParam(required = false) Long clienteId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate prazoDe,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate prazoAte,
            @RequestParam(required = false) Boolean atrasado) {
        return service.listar(status, clienteId, prazoDe, prazoAte, atrasado);
    }

    @GetMapping("/{id}")
    public PedidoResponse buscar(@PathVariable Long id) {
        return service.buscar(id);
    }

    @GetMapping("/{id}/total")
    public TotalResponse total(@PathVariable Long id) {
        return service.calcularTotal(id);
    }

    @PostMapping("/{id}/itens")
    @ResponseStatus(HttpStatus.CREATED)
    public PedidoResponse adicionarItem(@PathVariable Long id, @RequestBody @Valid ItemPedidoRequest req) {
        return service.adicionarItem(id, req);
    }

    @DeleteMapping("/{id}/itens/{itemId}")
    public PedidoResponse removerItem(@PathVariable Long id, @PathVariable Long itemId) {
        return service.removerItem(id, itemId);
    }

    @PostMapping("/{id}/confirmar")
    public PedidoResponse confirmar(@PathVariable Long id) {
        return service.confirmar(id);
    }

    @PostMapping("/{id}/cancelar")
    public PedidoResponse cancelar(@PathVariable Long id, @RequestBody @Valid AcaoPedidoRequest req) {
        return service.cancelar(id, req);
    }

    @PostMapping("/{id}/entregar")
    public PedidoResponse entregar(@PathVariable Long id, @RequestBody @Valid AcaoPedidoRequest req) {
        return service.entregar(id, req);
    }

    // --- Etapas que antecedem a entrega ---

    @PostMapping("/{id}/conferencia-materiais")
    public PedidoResponse concluirConferencia(@PathVariable Long id, @RequestBody @Valid AcaoPedidoRequest req) {
        return service.concluirConferencia(id, req);
    }

    @PostMapping("/{id}/producao/iniciar")
    public PedidoResponse iniciarProducao(@PathVariable Long id, @RequestBody @Valid AcaoPedidoRequest req) {
        return service.iniciarProducao(id, req);
    }

    @PostMapping("/{id}/producao/finalizar")
    public PedidoResponse finalizarProducao(@PathVariable Long id, @RequestBody @Valid AcaoPedidoRequest req) {
        return service.finalizarProducao(id, req);
    }

    @PostMapping("/{id}/pagamentos")
    @ResponseStatus(HttpStatus.CREATED)
    public PedidoResponse registrarPagamento(@PathVariable Long id, @RequestBody @Valid PagamentoRequest req) {
        return service.registrarPagamento(id, req);
    }
}
