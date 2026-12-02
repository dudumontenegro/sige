package br.edu.uniesp.sige.controller;

import br.edu.uniesp.sige.dto.AlteracaoPedidoResponse;
import br.edu.uniesp.sige.dto.AvaliacaoAlteracaoRequest;
import br.edu.uniesp.sige.dto.SolicitarAlteracaoRequest;
import br.edu.uniesp.sige.model.ColaboradorNaoAutorizadoException;
import br.edu.uniesp.sige.service.AlteracaoPedidoService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Alterações de encomenda: solicitação (ATENDIMENTO), avaliação (ADMINISTRACAO) e ciência (PRODUCAO);
 * PROPRIETARIO ativo executa qualquer etapa. Itens e alterações de outro pedido respondem 404.
 */
@RestController
@RequestMapping("/api/pedidos/{id}/alteracoes")
public class AlteracaoPedidoController {

    private final AlteracaoPedidoService service;

    public AlteracaoPedidoController(AlteracaoPedidoService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<AlteracaoPedidoResponse> solicitar(@PathVariable Long id, @RequestBody @Valid SolicitarAlteracaoRequest req) {
        AlteracaoPedidoResponse criada = service.solicitar(id, req);
        return ResponseEntity.created(URI.create("/api/pedidos/" + id + "/alteracoes/" + criada.id())).body(criada);
    }

    @GetMapping
    public List<AlteracaoPedidoResponse> historico(@PathVariable Long id) {
        return service.historico(id);
    }

    @GetMapping("/{alteracaoId}")
    public AlteracaoPedidoResponse detalhar(@PathVariable Long id, @PathVariable Long alteracaoId) {
        return service.detalhar(id, alteracaoId);
    }

    @PatchMapping("/{alteracaoId}/aprovar")
    public AlteracaoPedidoResponse aprovar(@PathVariable Long id, @PathVariable Long alteracaoId, @RequestBody @Valid AvaliacaoAlteracaoRequest req) {
        return service.aprovar(id, alteracaoId, req);
    }

    @PatchMapping("/{alteracaoId}/rejeitar")
    public AlteracaoPedidoResponse rejeitar(@PathVariable Long id, @PathVariable Long alteracaoId, @RequestBody @Valid AvaliacaoAlteracaoRequest req) {
        return service.rejeitar(id, alteracaoId, req);
    }

    @PatchMapping("/{alteracaoId}/ciencia")
    public AlteracaoPedidoResponse registrarCiencia(@PathVariable Long id, @PathVariable Long alteracaoId, @RequestBody @Valid AvaliacaoAlteracaoRequest req) {
        return service.registrarCiencia(id, alteracaoId, req);
    }

    // Nestas rotas o perfil vira 403 e as demais regras do agregado viram 409; as outras
    // exceções (404, 400, concorrência) seguem o TratadorDeErros global.

    @ExceptionHandler(ColaboradorNaoAutorizadoException.class)
    ProblemDetail naoAutorizado(ColaboradorNaoAutorizadoException e) {
        return problema(HttpStatus.FORBIDDEN, "Operação não permitida", "Colaborador inativo ou sem perfil para esta etapa da alteração");
    }

    @ExceptionHandler(IllegalStateException.class)
    ProblemDetail conflito(IllegalStateException e) {
        return problema(HttpStatus.CONFLICT, "Conflito com o estado do pedido", e.getMessage());
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, detalhe);
        p.setTitle(titulo);
        return p;
    }
}
