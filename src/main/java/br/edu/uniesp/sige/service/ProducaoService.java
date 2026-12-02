package br.edu.uniesp.sige.service;

import br.edu.uniesp.sige.dto.request.ConferenciaMaterialRequest;
import br.edu.uniesp.sige.dto.request.NecessidadeMaterialRequest;
import br.edu.uniesp.sige.dto.response.NecessidadeMaterialResponse;
import br.edu.uniesp.sige.dto.response.PedidoProducaoResponse;
import br.edu.uniesp.sige.exception.ProducaoException;
import br.edu.uniesp.sige.exception.RecursoNaoEncontradoException;
import br.edu.uniesp.sige.model.*;
import br.edu.uniesp.sige.repository.ColaboradorRepository;
import br.edu.uniesp.sige.repository.MaterialRepository;
import br.edu.uniesp.sige.repository.PedidoRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProducaoService {
    private final PedidoRepository pedidos;
    private final MaterialRepository materiais;
    private final ColaboradorRepository colaboradores;

    public ProducaoService(PedidoRepository pedidos, MaterialRepository materiais, ColaboradorRepository colaboradores) {
        this.pedidos = pedidos;
        this.materiais = materiais;
        this.colaboradores = colaboradores;
    }

    @Transactional
    public NecessidadeMaterialResponse adicionarMaterial(Long id, NecessidadeMaterialRequest request) {
        Pedido pedido = pedido(id);
        Material material = materiais.findById(request.materialId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Material", request.materialId()));
        NecessidadeMaterial necessidade;
        try {
            necessidade = pedido.adicionarMaterial(material, request.quantidade());
        } catch (IllegalStateException e) {
            throw conflito(e);
        }
        pedidos.flush();
        return NecessidadeMaterialResponse.de(necessidade);
    }

    public List<NecessidadeMaterialResponse> listarMateriais(Long id) {
        return pedido(id).getMateriais().stream().map(NecessidadeMaterialResponse::de).toList();
    }

    @Transactional
    public NecessidadeMaterialResponse conferir(Long id, Long necessidadeId, ConferenciaMaterialRequest request) {
        Pedido pedido = pedido(id);
        NecessidadeMaterial necessidade = pedido.getMateriais().stream()
                .filter(item -> necessidadeId.equals(item.getId()))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Necessidade do pedido", necessidadeId));
        Colaborador colaborador = produtor(request.colaboradorId());
        executar(() -> pedido.conferirMaterial(necessidade, request.disponivel(), colaborador));
        return NecessidadeMaterialResponse.de(necessidade);
    }

    @Transactional
    public void liberar(Long id, Long colaboradorId) {
        Pedido pedido = pedido(id);
        Colaborador colaborador = produtor(colaboradorId);
        executar(() -> pedido.concluirConferencia(colaborador));
    }

    @Transactional
    public void iniciar(Long id, Long colaboradorId) {
        Pedido pedido = pedido(id);
        Colaborador colaborador = produtor(colaboradorId);
        executar(() -> pedido.iniciarProducao(colaborador));
    }

    @Transactional
    public void finalizar(Long id, Long colaboradorId) {
        Pedido pedido = pedido(id);
        Colaborador colaborador = produtor(colaboradorId);
        executar(() -> pedido.finalizarProducao(colaborador));
    }

    public List<PedidoProducaoResponse> listarPedidos(StatusPedido status) {
        return pedidos.findAll(PedidoRepository.Filtros.status(status), Sort.by("id")).stream()
                .map(PedidoProducaoResponse::de).toList();
    }

    private Pedido pedido(Long id) {
        return pedidos.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Pedido", id));
    }

    private Colaborador produtor(Long id) {
        Colaborador colaborador = colaboradores.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Colaborador", id));
        Perfil perfil = colaborador.getPerfil();
        if (!colaborador.isAtivo() || (perfil != Perfil.PRODUCAO && perfil != Perfil.PROPRIETARIO)) {
            throw new ProducaoException(HttpStatus.FORBIDDEN, "COLABORADOR_NAO_AUTORIZADO",
                    "O colaborador precisa estar ativo e ter perfil de produção ou proprietário.", null);
        }
        return colaborador;
    }

    private static void executar(Runnable operacao) {
        try {
            operacao.run();
        } catch (IllegalStateException e) {
            throw conflito(e);
        }
    }

    private static ProducaoException conflito(IllegalStateException e) {
        String codigo = switch (e.getMessage()) {
            case "Há materiais indisponíveis" -> "MATERIAIS_INDISPONIVEIS";
            case "Alteração pendente de avaliação ou ciência" -> "ALTERACAO_PENDENTE";
            case "Pedido não liberado", "Produção não liberada", "Pedido encerrado",
                 "Material fora da preparação" -> "ESTADO_INCOMPATIVEL";
            default -> throw e;
        };
        return new ProducaoException(HttpStatus.CONFLICT, codigo, e.getMessage(), e);
    }
}
