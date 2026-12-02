package br.edu.uniesp.sige;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.edu.uniesp.sige.dto.SolicitarAlteracaoRequest;
import br.edu.uniesp.sige.model.Canal;
import br.edu.uniesp.sige.model.Cliente;
import br.edu.uniesp.sige.model.Colaborador;
import br.edu.uniesp.sige.model.Material;
import br.edu.uniesp.sige.model.Pedido;
import br.edu.uniesp.sige.model.Perfil;
import br.edu.uniesp.sige.repository.ClienteRepository;
import br.edu.uniesp.sige.repository.ColaboradorRepository;
import br.edu.uniesp.sige.repository.MaterialRepository;
import br.edu.uniesp.sige.repository.PedidoRepository;
import br.edu.uniesp.sige.service.AlteracaoPedidoService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Rotas de alterações. Sem @Transactional na classe: cada requisição roda na sua própria
 * transação, como em produção, e cada teste cria o seu pedido.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AlteracaoPedidoApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ClienteRepository clientes;
    @Autowired ColaboradorRepository colaboradores;
    @Autowired MaterialRepository materiais;
    @Autowired PedidoRepository pedidos;
    @Autowired AlteracaoPedidoService service;
    @Autowired PlatformTransactionManager txManager;

    static final LocalDate NOVO_PRAZO = LocalDate.now().plusDays(20);

    Cliente cliente;
    Colaborador atendente, producao, admin, entrega, proprietario, adminInativo;

    @BeforeEach
    void colaboradores() {
        cliente = clientes.save(new Cliente("Cliente", "83999990000", null));
        atendente = colaboradores.save(new Colaborador("Atendimento", Perfil.ATENDIMENTO));
        producao = colaboradores.save(new Colaborador("Produção", Perfil.PRODUCAO));
        admin = colaboradores.save(new Colaborador("Administração", Perfil.ADMINISTRACAO));
        entrega = colaboradores.save(new Colaborador("Entrega", Perfil.ENTREGA));
        proprietario = colaboradores.save(new Colaborador("Proprietária", Perfil.PROPRIETARIO));
        Colaborador inativo = new Colaborador("Admin inativo", Perfil.ADMINISTRACAO);
        inativo.desativar();
        adminInativo = colaboradores.save(inativo);
    }

    /** Pedido CONFIRMADO com um item: Caneca, 2 × 25,00, "Branca". */
    Pedido pedidoConfirmado() {
        Pedido p = new Pedido(cliente, atendente, Canal.WHATSAPP, LocalDate.now().plusDays(5));
        p.adicionarItem("Caneca", 2, "Branca", new BigDecimal("25.00"));
        p.confirmar();
        return pedidos.save(p);
    }

    Long itemId(Pedido p) {
        return p.getItens().getFirst().getId();
    }

    SolicitarAlteracaoRequest req(Pedido p, Long solicitanteId) {
        return new SolicitarAlteracaoRequest(itemId(p), solicitanteId, "Cor azul", 3, new BigDecimal("25.00"), NOVO_PRAZO);
    }

    ResultActions solicitar(Long pedidoId, Object corpo) throws Exception {
        return mvc.perform(post("/api/pedidos/{id}/alteracoes", pedidoId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo instanceof String s ? s : json.writeValueAsString(corpo)));
    }

    ResultActions acao(Long pedidoId, Long alteracaoId, String acao, Long colaboradorId) throws Exception {
        return mvc.perform(patch("/api/pedidos/{id}/alteracoes/{alt}/" + acao, pedidoId, alteracaoId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"colaboradorId\":" + colaboradorId + "}"));
    }

    Long idCriado(ResultActions r) throws Exception {
        JsonNode body = json.readTree(r.andReturn().getResponse().getContentAsString());
        return body.get("id").asLong();
    }

    // ---------- Fluxo principal ----------

    @Test
    void solicitaEConsultaHistoricoEDetalhe() throws Exception {
        Pedido p = pedidoConfirmado();
        ResultActions r = solicitar(p.getId(), req(p, atendente.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.pedidoId").value(p.getId()))
                .andExpect(jsonPath("$.itemId").value(itemId(p)))
                .andExpect(jsonPath("$.anterior.especificacao").value("Branca"))
                .andExpect(jsonPath("$.anterior.quantidade").value(2))
                .andExpect(jsonPath("$.anterior.subtotal").value(50.0))
                .andExpect(jsonPath("$.anterior.prazo").value(p.getPrazoEntrega().toString()))
                .andExpect(jsonPath("$.novo.especificacao").value("Cor azul"))
                .andExpect(jsonPath("$.novo.quantidade").value(3))
                .andExpect(jsonPath("$.novo.valorUnitario").value(25.0))
                .andExpect(jsonPath("$.novo.subtotal").value(75.0))
                .andExpect(jsonPath("$.novo.prazo").value(NOVO_PRAZO.toString()))
                .andExpect(jsonPath("$.solicitante.id").value(atendente.getId()))
                .andExpect(jsonPath("$.solicitadaEm").exists())
                .andExpect(jsonPath("$.avaliador").isEmpty())
                .andExpect(jsonPath("$.ciencia.registrada").value(false));
        Long altId = idCriado(r);
        r.andExpect(header().string("Location", endsWith("/api/pedidos/" + p.getId() + "/alteracoes/" + altId)));

        mvc.perform(get("/api/pedidos/{id}/alteracoes", p.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(altId));
        mvc.perform(get("/api/pedidos/{id}/alteracoes/{alt}", p.getId(), altId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(altId))
                .andExpect(jsonPath("$.status").value("PENDENTE"));
        // Solicitar não altera o item
        mvc.perform(get("/api/pedidos/{id}", p.getId()))
                .andExpect(jsonPath("$.itens[0].especificacao").value("Branca"))
                .andExpect(jsonPath("$.total").value(50.0));
    }

    @Test
    void rejeicaoMantemItemEPermiteNovaSolicitacao() throws Exception {
        Pedido p = pedidoConfirmado();
        Long altId = idCriado(solicitar(p.getId(), req(p, atendente.getId())));

        acao(p.getId(), altId, "rejeitar", admin.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJEITADA"))
                .andExpect(jsonPath("$.avaliador.id").value(admin.getId()))
                .andExpect(jsonPath("$.avaliadaEm").exists());
        mvc.perform(get("/api/pedidos/{id}", p.getId()))
                .andExpect(jsonPath("$.itens[0].especificacao").value("Branca"))
                .andExpect(jsonPath("$.itens[0].quantidade").value(2))
                .andExpect(jsonPath("$.prazoEntrega").value(p.getPrazoEntrega().toString()));

        acao(p.getId(), altId, "rejeitar", admin.getId()).andExpect(status().isConflict());
        acao(p.getId(), altId, "aprovar", admin.getId()).andExpect(status().isConflict());
        acao(p.getId(), altId, "ciencia", producao.getId()).andExpect(status().isConflict());

        solicitar(p.getId(), req(p, atendente.getId())).andExpect(status().isCreated());
    }

    @Test
    void aprovacaoRevisaItemPrazoEReiniciaPreparacao() throws Exception {
        Material tinta = materiais.save(new Material("Tinta", "ml"));
        Pedido p = new Pedido(cliente, atendente, Canal.WHATSAPP, LocalDate.now().plusDays(5));
        p.adicionarItem("Caneca", 2, "Branca", new BigDecimal("25.00"));
        p.confirmar();
        p.conferirMaterial(p.adicionarMaterial(tinta, BigDecimal.ONE), true, producao);
        p.concluirConferencia(producao);
        p.iniciarProducao(producao);
        p = pedidos.save(p);
        mvc.perform(get("/api/pedidos/{id}", p.getId()))
                .andExpect(jsonPath("$.status").value("EM_PRODUCAO"))
                .andExpect(jsonPath("$.materiaisConferidos").value(true));

        Long altId = idCriado(solicitar(p.getId(), req(p, atendente.getId())));

        // Ciência antes da aprovação é indevida e não aprova a alteração
        acao(p.getId(), altId, "ciencia", producao.getId()).andExpect(status().isConflict());
        mvc.perform(get("/api/pedidos/{id}/alteracoes/{alt}", p.getId(), altId))
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.ciencia.registrada").value(false));

        acao(p.getId(), altId, "aprovar", admin.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APROVADA"))
                .andExpect(jsonPath("$.avaliador.id").value(admin.getId()))
                .andExpect(jsonPath("$.ciencia.registrada").value(false));
        mvc.perform(get("/api/pedidos/{id}", p.getId()))
                .andExpect(jsonPath("$.status").value("CONFIRMADO"))
                .andExpect(jsonPath("$.materiaisConferidos").value(false))
                .andExpect(jsonPath("$.prazoEntrega").value(NOVO_PRAZO.toString()))
                .andExpect(jsonPath("$.itens[0].especificacao").value("Cor azul"))
                .andExpect(jsonPath("$.itens[0].quantidade").value(3))
                .andExpect(jsonPath("$.total").value(75.0));

        acao(p.getId(), altId, "aprovar", admin.getId()).andExpect(status().isConflict());
        acao(p.getId(), altId, "rejeitar", admin.getId()).andExpect(status().isConflict());
        // Aprovada sem ciência ainda bloqueia nova solicitação
        solicitar(p.getId(), req(p, atendente.getId())).andExpect(status().isConflict());

        acao(p.getId(), altId, "ciencia", producao.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APROVADA"))
                .andExpect(jsonPath("$.ciencia.registrada").value(true))
                .andExpect(jsonPath("$.ciencia.colaborador.id").value(producao.getId()))
                .andExpect(jsonPath("$.ciencia.em").exists());
        acao(p.getId(), altId, "ciencia", producao.getId()).andExpect(status().isConflict());

        solicitar(p.getId(), req(p, atendente.getId())).andExpect(status().isCreated());
    }

    // ---------- 403: perfil e inatividade ----------

    @Test
    void perfilErradoOuInativoRecebe403() throws Exception {
        Pedido p = pedidoConfirmado();
        solicitar(p.getId(), req(p, producao.getId())).andExpect(status().isForbidden());
        solicitar(p.getId(), req(p, admin.getId())).andExpect(status().isForbidden());

        Long altId = idCriado(solicitar(p.getId(), req(p, atendente.getId())));
        acao(p.getId(), altId, "aprovar", atendente.getId()).andExpect(status().isForbidden());
        acao(p.getId(), altId, "rejeitar", producao.getId()).andExpect(status().isForbidden());
        acao(p.getId(), altId, "aprovar", adminInativo.getId()).andExpect(status().isForbidden());
        acao(p.getId(), altId, "aprovar", admin.getId()).andExpect(status().isOk());
        acao(p.getId(), altId, "ciencia", admin.getId()).andExpect(status().isForbidden());
        acao(p.getId(), altId, "ciencia", entrega.getId()).andExpect(status().isForbidden());
        acao(p.getId(), altId, "ciencia", producao.getId()).andExpect(status().isOk());
    }

    @Test
    void proprietarioAtivoExecutaTodasAsEtapas() throws Exception {
        Pedido p = pedidoConfirmado();
        Long altId = idCriado(solicitar(p.getId(), req(p, proprietario.getId())).andExpect(status().isCreated()));
        acao(p.getId(), altId, "aprovar", proprietario.getId()).andExpect(status().isOk());
        acao(p.getId(), altId, "ciencia", proprietario.getId()).andExpect(status().isOk());

        proprietario.desativar();
        colaboradores.save(proprietario);
        solicitar(p.getId(), req(p, proprietario.getId())).andExpect(status().isForbidden());
    }

    // ---------- 404: IDs inexistentes e filhos de outro pedido ----------

    @Test
    void idsInexistentesOuDeOutroPedidoRecebem404() throws Exception {
        Pedido p = pedidoConfirmado();
        Pedido outro = pedidoConfirmado();
        Long altOutro = idCriado(solicitar(outro.getId(), req(outro, atendente.getId())));

        solicitar(999_999L, req(p, atendente.getId())).andExpect(status().isNotFound());
        solicitar(p.getId(), req(outro, atendente.getId())).andExpect(status().isNotFound()); // item de outro pedido
        solicitar(p.getId(), req(p, 999_999L)).andExpect(status().isNotFound());
        mvc.perform(get("/api/pedidos/{id}/alteracoes", 999_999L)).andExpect(status().isNotFound());
        mvc.perform(get("/api/pedidos/{id}/alteracoes/{alt}", p.getId(), altOutro)).andExpect(status().isNotFound());
        mvc.perform(get("/api/pedidos/{id}/alteracoes/{alt}", p.getId(), 999_999L)).andExpect(status().isNotFound());
        acao(p.getId(), altOutro, "aprovar", admin.getId()).andExpect(status().isNotFound());
        acao(p.getId(), altOutro, "rejeitar", admin.getId()).andExpect(status().isNotFound());
        acao(p.getId(), altOutro, "ciencia", producao.getId()).andExpect(status().isNotFound());
        acao(outro.getId(), altOutro, "aprovar", 999_999L).andExpect(status().isNotFound());
    }

    // ---------- 400: campos inválidos ----------

    @Test
    void camposInvalidosRecebem400() throws Exception {
        Pedido p = pedidoConfirmado();
        Long item = itemId(p), sol = atendente.getId();
        String base = "{\"itemId\":%d,\"solicitanteId\":%d,\"novaEspecificacao\":%s,\"novaQuantidade\":%s,\"novoValor\":%s,\"novoPrazo\":%s}";
        String ok = "\"" + NOVO_PRAZO + "\"";
        String[] invalidos = {
                base.formatted(item, sol, "\"   \"", "3", "25.00", ok),                       // especificação vazia
                base.formatted(item, sol, "\"" + "x".repeat(4001) + "\"", "3", "25.00", ok),  // > 4000 caracteres
                base.formatted(item, sol, "\"Azul\"", "0", "25.00", ok),                      // quantidade não positiva
                base.formatted(item, sol, "\"Azul\"", "2.5", "25.00", ok),                    // quantidade não inteira
                base.formatted(item, sol, "\"Azul\"", "3", "-1.00", ok),                      // valor negativo
                base.formatted(item, sol, "\"Azul\"", "3", "25.001", ok),                     // mais de 2 casas
                base.formatted(item, sol, "\"Azul\"", "3", "25.00", "\"" + LocalDate.now().minusDays(1) + "\""), // prazo vencido
                base.formatted(item, sol, "\"Azul\"", "3", "25.00", "\"15/01/2027\""),        // formato de data
                "{\"solicitanteId\":" + sol + ",\"novaEspecificacao\":\"Azul\",\"novaQuantidade\":3,\"novoValor\":25,\"novoPrazo\":" + ok + "}", // sem itemId
        };
        for (String corpo : invalidos) {
            solicitar(p.getId(), corpo).andExpect(status().isBadRequest());
        }
        // Limites aceitos: 4000 caracteres, valor zero e prazo hoje
        solicitar(p.getId(), base.formatted(item, sol, "\"" + "x".repeat(4000) + "\"", "1", "0", "\"" + LocalDate.now() + "\""))
                .andExpect(status().isCreated());
    }

    @Test
    void acaoSemColaboradorRecebe400() throws Exception {
        Pedido p = pedidoConfirmado();
        Long altId = idCriado(solicitar(p.getId(), req(p, atendente.getId())));
        for (String acao : new String[] {"aprovar", "rejeitar", "ciencia"}) {
            mvc.perform(patch("/api/pedidos/{id}/alteracoes/{alt}/" + acao, p.getId(), altId)
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest());
        }
    }

    // ---------- 409: bloqueios ----------

    @Test
    void pedidoEmRascunhoNaoEElegivel() throws Exception {
        Pedido p = new Pedido(cliente, atendente, Canal.WHATSAPP, LocalDate.now().plusDays(5));
        p.adicionarItem("Caneca", 2, "Branca", new BigDecimal("25.00"));
        p = pedidos.save(p);
        solicitar(p.getId(), req(p, atendente.getId())).andExpect(status().isConflict());
    }

    @Test
    void segundaSolicitacaoComPendenteEBloqueada() throws Exception {
        Pedido p = pedidoConfirmado();
        solicitar(p.getId(), req(p, atendente.getId())).andExpect(status().isCreated());
        solicitar(p.getId(), req(p, atendente.getId())).andExpect(status().isConflict());
        mvc.perform(get("/api/pedidos/{id}/alteracoes", p.getId())).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void pedidoEncerradoBloqueiaSolicitacaoEAvaliacao() throws Exception {
        Pedido p = pedidoConfirmado();
        Long altId = idCriado(solicitar(p.getId(), req(p, atendente.getId())));
        mvc.perform(post("/api/pedidos/{id}/cancelar", p.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"colaboradorId\":" + admin.getId() + ",\"motivo\":\"Desistência\"}"))
                .andExpect(status().isOk());

        acao(p.getId(), altId, "aprovar", admin.getId()).andExpect(status().isConflict());
        acao(p.getId(), altId, "rejeitar", admin.getId()).andExpect(status().isConflict());
        acao(p.getId(), altId, "ciencia", producao.getId()).andExpect(status().isConflict());
        solicitar(p.getId(), req(p, atendente.getId())).andExpect(status().isConflict());
    }

    @Test
    void novoTotalInferiorAoRecebidoBloqueiaAprovacao() throws Exception {
        Pedido p = pedidoConfirmado();
        mvc.perform(post("/api/pedidos/{id}/pagamentos", p.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"colaboradorId\":" + admin.getId() + ",\"valor\":50.00,\"forma\":\"PIX\"}"))
                .andExpect(status().isCreated());
        var reducao = new SolicitarAlteracaoRequest(itemId(p), atendente.getId(), "Só uma", 1, new BigDecimal("25.00"), NOVO_PRAZO);
        Long altId = idCriado(solicitar(p.getId(), reducao).andExpect(status().isCreated()));

        acao(p.getId(), altId, "aprovar", admin.getId()).andExpect(status().isConflict());
        mvc.perform(get("/api/pedidos/{id}/alteracoes/{alt}", p.getId(), altId)).andExpect(jsonPath("$.status").value("PENDENTE"));
        mvc.perform(get("/api/pedidos/{id}", p.getId())).andExpect(jsonPath("$.itens[0].quantidade").value(2));
        // Rejeitar continua possível
        acao(p.getId(), altId, "rejeitar", admin.getId()).andExpect(status().isOk());
    }

    @Test
    void solicitacoesConcorrentesGeramConflitoDeVersao() {
        Pedido p = pedidoConfirmado();
        TransactionTemplate externa = new TransactionTemplate(txManager);
        TransactionTemplate nova = new TransactionTemplate(txManager);
        nova.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        externa.executeWithoutResult(tx -> {
            // A transação externa lê o pedido (sem alterações) e o mantém em memória...
            Pedido lido = pedidos.findById(p.getId()).orElseThrow();
            lido.getAlteracoes().size();
            lido.getItens().size();
            // ...enquanto outra requisição solicita e confirma uma alteração.
            nova.executeWithoutResult(t -> service.solicitar(p.getId(), req(p, atendente.getId())));
            // A segunda solicitação passa nas regras com a cópia antiga, mas a @Version a barra.
            assertThrows(OptimisticLockingFailureException.class, () -> service.solicitar(p.getId(), req(p, atendente.getId())));
            tx.setRollbackOnly();
        });
    }

    // ---------- Especificação só muda por alteração após a confirmação ----------

    @Test
    void itemNaoEditavelDiretamenteAposConfirmacao() throws Exception {
        Pedido p = pedidoConfirmado();
        String item = "{\"produto\":\"Caneca\",\"quantidade\":1,\"especificacao\":\"Verde\",\"valorUnitario\":10}";
        mvc.perform(put("/api/pedidos/{id}/itens/{item}", p.getId(), itemId(p)).contentType(MediaType.APPLICATION_JSON).content(item))
                .andExpect(status().isMethodNotAllowed());
        mvc.perform(patch("/api/pedidos/{id}/itens/{item}", p.getId(), itemId(p)).contentType(MediaType.APPLICATION_JSON).content(item))
                .andExpect(status().isMethodNotAllowed());
        mvc.perform(post("/api/pedidos/{id}/itens", p.getId()).contentType(MediaType.APPLICATION_JSON).content(item))
                .andExpect(status().is4xxClientError());
        mvc.perform(get("/api/pedidos/{id}", p.getId()))
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].especificacao").value("Branca"));
    }
}
