package br.edu.uniesp.sige.controller;

import br.edu.uniesp.sige.dto.ColaboradorRequest;
import br.edu.uniesp.sige.dto.ColaboradorResponse;
import br.edu.uniesp.sige.service.ColaboradorService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/colaboradores")
public class ColaboradorController {
    private final ColaboradorService service;

    public ColaboradorController(ColaboradorService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<ColaboradorResponse> cadastrar(@RequestBody @Valid ColaboradorRequest req) {
        ColaboradorResponse criado = service.cadastrar(req);
        return ResponseEntity.created(URI.create("/colaboradores/" + criado.id())).body(criado);
    }

    @GetMapping
    public List<ColaboradorResponse> listar() { return service.listar(); }

    @GetMapping("/{id}")
    public ColaboradorResponse buscar(@PathVariable Long id) { return service.buscar(id); }

    @PutMapping("/{id}")
    public ColaboradorResponse atualizar(@PathVariable Long id, @RequestBody @Valid ColaboradorRequest req) {
        return service.atualizar(id, req);
    }

    @PatchMapping("/{id}/desativar")
    public ResponseEntity<Void> desativar(@PathVariable Long id) {
        service.desativar(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/ativar")
    public ResponseEntity<Void> ativar(@PathVariable Long id) {
        service.ativar(id);
        return ResponseEntity.noContent().build();
    }
}
