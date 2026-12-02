package br.edu.uniesp.sige.service;

import br.edu.uniesp.sige.dto.request.CadastroMaterialRequest;
import br.edu.uniesp.sige.dto.request.RenomearMaterialRequest;
import br.edu.uniesp.sige.dto.response.MaterialResponse;
import br.edu.uniesp.sige.exception.RecursoNaoEncontradoException;
import br.edu.uniesp.sige.model.Material;
import br.edu.uniesp.sige.repository.MaterialRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MaterialService {
    private final MaterialRepository materiais;

    public MaterialService(MaterialRepository materiais) {
        this.materiais = materiais;
    }

    @Transactional
    public MaterialResponse cadastrar(CadastroMaterialRequest request) {
        return MaterialResponse.de(materiais.save(new Material(request.nome(), request.unidade())));
    }

    public List<MaterialResponse> listar() {
        return materiais.findAll(Sort.by("id")).stream().map(MaterialResponse::de).toList();
    }

    public MaterialResponse buscar(Long id) {
        return MaterialResponse.de(material(id));
    }

    @Transactional
    public MaterialResponse renomear(Long id, RenomearMaterialRequest request) {
        Material material = material(id);
        material.renomear(request.nome());
        return MaterialResponse.de(material);
    }

    private Material material(Long id) {
        return materiais.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Material", id));
    }
}
