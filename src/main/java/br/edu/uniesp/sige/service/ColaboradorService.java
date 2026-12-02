package br.edu.uniesp.sige.service;

import br.edu.uniesp.sige.dto.ColaboradorRequest;
import br.edu.uniesp.sige.dto.ColaboradorResponse;
import br.edu.uniesp.sige.exception.RecursoNaoEncontradoException;
import br.edu.uniesp.sige.model.Colaborador;
import br.edu.uniesp.sige.repository.ColaboradorRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ColaboradorService {
    private final ColaboradorRepository colaboradores;

    public ColaboradorService(ColaboradorRepository colaboradores) { this.colaboradores = colaboradores; }

    public ColaboradorResponse cadastrar(ColaboradorRequest req) {
        return ColaboradorResponse.de(colaboradores.save(new Colaborador(req.nome(), req.perfil())));
    }

    @Transactional(readOnly = true)
    public ColaboradorResponse buscar(Long id) { return ColaboradorResponse.de(colaborador(id)); }

    @Transactional(readOnly = true)
    public List<ColaboradorResponse> listar() {
        return colaboradores.findAll().stream().map(ColaboradorResponse::de).toList();
    }

    public ColaboradorResponse atualizar(Long id, ColaboradorRequest req) {
        Colaborador colaborador = colaborador(id);
        colaborador.renomear(req.nome());
        colaborador.alterarPerfil(req.perfil());
        return ColaboradorResponse.de(colaboradores.save(colaborador));
    }

    public void desativar(Long id) {
        Colaborador colaborador = colaborador(id);
        colaborador.desativar();
        colaboradores.save(colaborador);
    }

    public void ativar(Long id) {
        Colaborador colaborador = colaborador(id);
        colaborador.reativar();
        colaboradores.save(colaborador);
    }

    private Colaborador colaborador(Long id) {
        return colaboradores.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Colaborador", id));
    }
}
