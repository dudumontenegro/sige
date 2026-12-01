package br.edu.uniesp.sige;

import br.edu.uniesp.sige.model.Canal;
import br.edu.uniesp.sige.model.Cliente;
import br.edu.uniesp.sige.model.Colaborador;
import br.edu.uniesp.sige.model.Pedido;
import br.edu.uniesp.sige.model.Perfil;
import br.edu.uniesp.sige.model.StatusPedido;
import br.edu.uniesp.sige.repository.ClienteRepository;
import br.edu.uniesp.sige.repository.ColaboradorRepository;
import br.edu.uniesp.sige.repository.PedidoRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ProducaoApiTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ClienteRepository clientes;
    @Autowired ColaboradorRepository colaboradores;
    @Autowired PedidoRepository pedidos;

    private Cliente cliente;
    private Colaborador atendente;
    private Colaborador produtor;
    private Pedido pedido;

    @BeforeEach
    void preparar() {
        cliente = clientes.save(new Cliente("Cliente produção", "83900000000", null));
        atendente = colaboradores.save(new Colaborador("Atendimento", Perfil.ATENDIMENTO));
        produtor = colaboradores.save(new Colaborador("Produção", Perfil.PRODUCAO));
        pedido = novoPedido();
    }

    @Test
    void gerenciaMaterialEExecutaFluxoCompleto() throws Exception {
        long materialId = cadastrarMaterial();
        mvc.perform(get("/materiais")).andExpect(status().isOk());
        mvc.perform(get("/materiais/{id}", materialId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.unidade").value("folha"));
        mvc.perform(put("/materiais/{id}", materialId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Papel reciclado\",\"unidade\":\"kg\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Papel reciclado"))
                .andExpect(jsonPath("$.unidade").value("folha"));

        long necessidade = associar(pedido, materialId);
        mvc.perform(get("/pedidos/{id}/materiais", pedido.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(necessidade));

        acao("liberar", produtor).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("MATERIAIS_INDISPONIVEIS"));
        assertThat(pedidos.findById(pedido.getId()).orElseThrow().isMateriaisConferidos()).isFalse();
        mvc.perform(patch("/pedidos/{id}/materiais/{necessidade}/conferir", pedido.getId(), necessidade)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"disponivel\":true,\"colaboradorId\":" + produtor.getId() + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.disponivel").value(true));
        acao("liberar", produtor).andExpect(status().isNoContent());
        assertThat(pedidos.findById(pedido.getId()).orElseThrow().getStatus()).isEqualTo(StatusPedido.CONFIRMADO);
        acao("iniciar", produtor).andExpect(status().isNoContent());
        acao("finalizar", produtor).andExpect(status().isNoContent());
        assertThat(pedidos.findById(pedido.getId()).orElseThrow().getStatus()).isEqualTo(StatusPedido.PRONTO);
        mvc.perform(get("/producao/pedidos").param("status", "PRONTO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + pedido.getId() + ")].status").value(org.hamcrest.Matchers.hasItem("PRONTO")));
    }

    @Test
    void exigeConferenciaExplicitaMesmoSemMateriaisEBloqueiaAlteracaoPendente() throws Exception {
        acao("iniciar", produtor).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("ESTADO_INCOMPATIVEL"));
        pedido.solicitarAlteracao(pedido.getItens().getFirst(), atendente, "Outra cor", 2,
                BigDecimal.TEN, LocalDate.now().plusDays(10));
        pedidos.save(pedido);

        acao("liberar", produtor).andExpect(status().isNoContent());
        acao("iniciar", produtor).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("ALTERACAO_PENDENTE"));
        assertThat(pedidos.findById(pedido.getId()).orElseThrow().getStatus()).isEqualTo(StatusPedido.CONFIRMADO);
    }

    @Test
    void rejeitaEntradaInvalidaColaboradorSemPermissaoEFilhoDeOutroPedido() throws Exception {
        long materialId = cadastrarMaterial();
        mvc.perform(post("/pedidos/{id}/materiais", pedido.getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"materialId\":" + materialId + ",\"quantidade\":0.1234}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.quantidade").exists());
        mvc.perform(get("/pedidos/{id}/materiais", pedido.getId())).andExpect(content().json("[]"));
        mvc.perform(get("/materiais/0")).andExpect(status().isBadRequest());
        mvc.perform(get("/producao/pedidos").param("status", "INVALIDO")).andExpect(status().isBadRequest());

        acao("liberar", atendente).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("COLABORADOR_NAO_AUTORIZADO"));
        produtor.desativar();
        colaboradores.save(produtor);
        acao("liberar", produtor).andExpect(status().isForbidden());

        long necessidade = associar(novoPedido(), materialId);
        mvc.perform(patch("/pedidos/{id}/materiais/{necessidade}/conferir", pedido.getId(), necessidade)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"disponivel\":true,\"colaboradorId\":" + atendente.getId() + "}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("RECURSO_NAO_ENCONTRADO"));
        mvc.perform(get("/materiais/{id}", Long.MAX_VALUE)).andExpect(status().isNotFound());
    }

    private Pedido novoPedido() {
        var novo = new Pedido(cliente, atendente, Canal.values()[0], LocalDate.now().plusDays(7));
        novo.adicionarItem("Cartão", 1, "Cor verde", BigDecimal.TEN);
        novo.confirmar();
        return pedidos.save(novo);
    }

    private long cadastrarMaterial() throws Exception {
        var resposta = mvc.perform(post("/materiais").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Papel kraft\",\"unidade\":\"folha\"}"))
                .andExpect(status().isCreated()).andExpect(header().exists("Location")).andReturn().getResponse();
        return json.readTree(resposta.getContentAsString()).get("id").asLong();
    }

    private long associar(Pedido alvo, long materialId) throws Exception {
        var resposta = mvc.perform(post("/pedidos/{id}/materiais", alvo.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"materialId\":" + materialId + ",\"quantidade\":10.000}"))
                .andExpect(status().isCreated()).andReturn().getResponse();
        return json.readTree(resposta.getContentAsString()).get("id").asLong();
    }

    private org.springframework.test.web.servlet.ResultActions acao(String acao, Colaborador colaborador) throws Exception {
        return mvc.perform(patch("/pedidos/{id}/producao/{acao}", pedido.getId(), acao)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"colaboradorId\":" + colaborador.getId() + "}"));
    }
}
