package br.edu.uniesp.sige.controller;

import br.edu.uniesp.sige.dto.request.CadastroMaterialRequest;
import br.edu.uniesp.sige.dto.request.RenomearMaterialRequest;
import br.edu.uniesp.sige.dto.response.MaterialResponse;
import br.edu.uniesp.sige.service.MaterialService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping({"/materiais", "/api/materiais"})
public class MaterialController {
    private final MaterialService service;

    public MaterialController(MaterialService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<MaterialResponse> cadastrar(@RequestBody @Valid CadastroMaterialRequest request) {
        MaterialResponse material = service.cadastrar(request);
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(material.id()).toUri();
        return ResponseEntity.created(location).body(material);
    }

    @GetMapping
    public List<MaterialResponse> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    public MaterialResponse buscar(@PathVariable @Positive Long id) {
        return service.buscar(id);
    }

    @PutMapping("/{id}")
    public MaterialResponse renomear(@PathVariable @Positive Long id,
                                     @RequestBody @Valid RenomearMaterialRequest request) {
        return service.renomear(id, request);
    }
}
