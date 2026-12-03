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
@RequestMapping("/api/pedidos") // indica que o endpoint será /api/pedidos
public class PedidoController {

    private final PedidoService service;

    public PedidoController(PedidoService service) {
        this.service = service;
    }

    @PostMapping // indica que o endpoint será /api/pedidos e que um dos método HTTP será POST
    public ResponseEntity<PedidoResponse> cadastrar(@RequestBody @Valid PedidoRequest req) {
        PedidoResponse criado = service.cadastrar(req);
        return ResponseEntity.created(URI.create("/api/pedidos/" + criado.id())).body(criado);
    }

    @GetMapping
    public List<PedidoResponse> listar(
            @RequestParam(required = false) StatusPedido status,  // parametros opicionais para filtrar a listagem de pedidos, e entregar junto a ?status=PENDENTE
            @RequestParam(required = false) Long clienteId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate prazoDe,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate prazoAte,
            @RequestParam(required = false) Boolean atrasado) {
        return service.listar(status, clienteId, prazoDe, prazoAte, atrasado); // qnd não preenchido retorna null
    }

    @GetMapping("/{id}") //busca o pedido pathvariable captura o valor do id do pedido na url
    public PedidoResponse buscar(@PathVariable Long id) {
        return service.buscar(id);
    }

    @GetMapping("/{id}/total") // calcula o total do pedido
    public TotalResponse total(@PathVariable Long id) {
        return service.calcularTotal(id);
    }

    @PostMapping("/{id}/itens") // adiciona um item ao pedido
    @ResponseStatus(HttpStatus.CREATED)
    public PedidoResponse adicionarItem(@PathVariable Long id, @RequestBody @Valid ItemPedidoRequest req) {
        return service.adicionarItem(id, req);
    }

    @DeleteMapping("/{id}/itens/{itemId}") // quando eu quero remover um item do pedido, eu passo o id do pedido e o id do item que quero remover
    public PedidoResponse removerItem(@PathVariable Long id, @PathVariable Long itemId) {
        return service.removerItem(id, itemId);
    }

    @PostMapping("/{id}/confirmar") // confirma o pedido e altera o status do pedido para CONFIRMADO, e não permite mais alterações no pedido
    public PedidoResponse confirmar(@PathVariable Long id) {
        return service.confirmar(id);
    }

    @PostMapping("/{id}/cancelar") // cancela o pedido e altera o status do pedido para CANCELADO, e não permite mais alterações no pedido
    public PedidoResponse cancelar(@PathVariable Long id, @RequestBody @Valid AcaoPedidoRequest req) {
        return service.cancelar(id, req);
    }

    @PostMapping("/{id}/entregar") // realiza a entrega do pedido e altera o status do pedido para ENTREGUE, e não permite mais alterações no pedido
    public PedidoResponse entregar(@PathVariable Long id, @RequestBody @Valid AcaoPedidoRequest req) {
        return service.entregar(id, req);
    }

    // --- Etapas que antecedem a entrega ---

    @PostMapping("/{id}/conferencia-materiais") // identifica quem realizou a conferencia, marca materiais como conferidos e altera o status do pedido para CONFERENCIA_MATERIAIS
    public PedidoResponse concluirConferencia(@PathVariable Long id, @RequestBody @Valid AcaoPedidoRequest req) {
        return service.concluirConferencia(id, req);
    }

    @PostMapping("/{id}/producao/iniciar") // inicia a produção do pedido e altera o status do pedido para EM_PRODUCAO, exige que esteja com o status do pedido em CONFIRMADO
    public PedidoResponse iniciarProducao(@PathVariable Long id, @RequestBody @Valid AcaoPedidoRequest req) {
        return service.iniciarProducao(id, req);
    }

    @PostMapping("/{id}/producao/finalizar") // finaliza o produto e altera o status do pedido para PRONTO, exige que esteja com o status do pedido em PRODUCAO
    public PedidoResponse finalizarProducao(@PathVariable Long id, @RequestBody @Valid AcaoPedidoRequest req) {
        return service.finalizarProducao(id, req);
    }

    @PostMapping("/{id}/pagamentos") // registra um pagamento do pedido, exige que esteja com o status do pedido em CONFIRMADO, PRODUCAO ou PRONTO
    @ResponseStatus(HttpStatus.CREATED)
    public PedidoResponse registrarPagamento(@PathVariable Long id, @RequestBody @Valid PagamentoRequest req) {
        return service.registrarPagamento(id, req);
    }
}
