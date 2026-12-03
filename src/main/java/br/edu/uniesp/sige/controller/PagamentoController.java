package br.edu.uniesp.sige.controller;

import br.edu.uniesp.sige.dto.PagamentoRequest;
import br.edu.uniesp.sige.dto.PagamentoResponse;
import br.edu.uniesp.sige.dto.SituacaoFinanceiraResponse;
import br.edu.uniesp.sige.dto.request.EstornoPagamentoRequest;
import br.edu.uniesp.sige.service.PagamentoService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pedidos/{id}")
public class PagamentoController {

    private final PagamentoService service;

    public PagamentoController(PagamentoService service) {
        this.service = service;
    }

    @PostMapping("/pagamentos")
    public ResponseEntity<PagamentoResponse> registrar(
            @PathVariable Long id,
            @RequestBody @Valid PagamentoRequest request) {
        PagamentoResponse response = service.registrar(id, request);
        return ResponseEntity.created(URI.create("/api/pedidos/" + id + "/pagamentos/" + response.id()))
                .body(response);
    }

    @GetMapping("/pagamentos")
    public List<PagamentoResponse> historico(@PathVariable Long id) {
        return service.historico(id);
    }

    @GetMapping("/financeiro")
    public SituacaoFinanceiraResponse financeiro(@PathVariable Long id) {
        return service.financeiro(id);
    }

    @PatchMapping("/pagamentos/{pagamentoId}/estornar")
    public PagamentoResponse estornar(
            @PathVariable Long id,
            @PathVariable Long pagamentoId,
            @RequestBody @Valid EstornoPagamentoRequest request) {
        return service.estornar(id, pagamentoId, request);
    }
}
