package br.edu.uniesp.sige;

import br.edu.uniesp.sige.model.Canal;
import br.edu.uniesp.sige.model.Cliente;
import br.edu.uniesp.sige.model.Colaborador;
import br.edu.uniesp.sige.model.Pedido;
import br.edu.uniesp.sige.model.Perfil;
import br.edu.uniesp.sige.repository.ClienteRepository;
import br.edu.uniesp.sige.repository.ColaboradorRepository;
import br.edu.uniesp.sige.repository.PedidoRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PagamentoApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ClienteRepository clientes;
    @Autowired ColaboradorRepository colaboradores;
    @Autowired PedidoRepository pedidos;

    private Pedido pedido;
    private Colaborador admin;
    private Colaborador atendimento;

    @BeforeEach
    void preparar() {
        Cliente cliente = clientes.save(new Cliente("Cliente pagamentos", "83900000000", null));
        Colaborador atendente = colaboradores.save(new Colaborador("Atendimento", Perfil.ATENDIMENTO));
        admin = colaboradores.save(new Colaborador("Administração", Perfil.ADMINISTRACAO));
        atendimento = colaboradores.save(new Colaborador("Atendente", Perfil.ATENDIMENTO));
        pedido = new Pedido(cliente, atendente, Canal.values()[0], LocalDate.now().plusDays(7));
        pedido.adicionarItem("Encomenda", 2, "Unidade", new BigDecimal("50.00"));
        pedido.confirmar();
        pedido = pedidos.saveAndFlush(pedido);
    }

    @Test
    void registraPagamentoParcialDepoisQuitaEPreservaHistorico() throws Exception {
        long pagamentoId = registrar("40.00");
        mvc.perform(get("/api/pedidos/{id}/financeiro", pedido.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(100.00))
                .andExpect(jsonPath("$.totalPago").value(40.00))
                .andExpect(jsonPath("$.saldo").value(60.00))
                .andExpect(jsonPath("$.quitado").value(false));

        registrar("60.00");
        mvc.perform(get("/api/pedidos/{id}/financeiro", pedido.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPago").value(100.00))
                .andExpect(jsonPath("$.saldo").value(0.00))
                .andExpect(jsonPath("$.quitado").value(true));
        mvc.perform(get("/api/pedidos/{id}/pagamentos", pedido.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(pagamentoId))
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(2)));
    }

    @Test
    void excedenteNaoRegistraPagamento() throws Exception {
        mvc.perform(post("/api/pedidos/{id}/pagamentos", pedido.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("100.01", admin.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PAGAMENTO_EXCEDE_SALDO"));

        mvc.perform(get("/api/pedidos/{id}/financeiro", pedido.getId()))
                .andExpect(jsonPath("$.totalPago").value(0.00))
                .andExpect(jsonPath("$.saldo").value(100.00));
        mvc.perform(get("/api/pedidos/{id}/pagamentos", pedido.getId()))
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(0)));
    }

    @Test
    void rejeitaValoresEFormasInvalidas() throws Exception {
        List<String> corposInvalidos = List.of(
                "{\"valor\":null,\"forma\":\"PIX\",\"responsavelId\":" + admin.getId() + "}",
                body("0.00", admin.getId()),
                body("-1.00", admin.getId()),
                body("1.001", admin.getId()),
                body("1000000000000.00", admin.getId()),
                "{\"valor\":1.00,\"forma\":\"BOLETO\",\"responsavelId\":" + admin.getId() + "}");

        for (String requestBody : corposInvalidos) {
            mvc.perform(post("/api/pedidos/{id}/pagamentos", pedido.getId())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestBody))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/pedidos/{id}/financeiro", pedido.getId()))
                .andExpect(jsonPath("$.totalPago").value(0.00));
    }

    @Test
    void rejeitaPedidoRascunhoEEncerrado() throws Exception {
        Cliente clienteRascunho = clientes.save(new Cliente("Rascunho", "83900000002", null));
        Colaborador atendenteRascunho = colaboradores.save(
                new Colaborador("Atendimento rascunho", Perfil.ATENDIMENTO));
        Pedido rascunho = new Pedido(clienteRascunho, atendenteRascunho,
                Canal.values()[0], LocalDate.now().plusDays(7));
        rascunho.adicionarItem("Rascunho", 1, "Unidade", BigDecimal.TEN);
        rascunho = pedidos.saveAndFlush(rascunho);

        mvc.perform(post("/api/pedidos/{id}/pagamentos", rascunho.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("1.00", admin.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PEDIDO_RASCUNHO"));

        Cliente clienteEncerrado = clientes.save(new Cliente("Encerrado", "83900000003", null));
        Colaborador atendenteEncerrado = colaboradores.save(
                new Colaborador("Atendimento encerrado", Perfil.ATENDIMENTO));
        Pedido encerrado = new Pedido(clienteEncerrado, atendenteEncerrado,
                Canal.values()[0], LocalDate.now().plusDays(7));
        encerrado.adicionarItem("Encerrado", 1, "Unidade", BigDecimal.TEN);
        encerrado.cancelar("Teste de encerramento", admin);
        encerrado = pedidos.saveAndFlush(encerrado);
        mvc.perform(post("/api/pedidos/{id}/pagamentos", encerrado.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("1.00", admin.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PEDIDO_ENCERRADO"));
        mvc.perform(get("/api/pedidos/{id}/financeiro", encerrado.getId()))
                .andExpect(jsonPath("$.totalPago").value(0.00));
    }

    @Test
    void estornoMantemRegistroERecalculaSaldo() throws Exception {
        long pagamentoId = registrar("40.00");
        mvc.perform(patch("/api/pedidos/{id}/pagamentos/{pagamentoId}/estornar",
                        pedido.getId(), pagamentoId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"responsavelId\":" + admin.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(pagamentoId))
                .andExpect(jsonPath("$.estornado").value(true));

        mvc.perform(get("/api/pedidos/{id}/pagamentos", pedido.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$[0].estornado").value(true));
        mvc.perform(get("/api/pedidos/{id}/financeiro", pedido.getId()))
                .andExpect(jsonPath("$.totalPago").value(0.00))
                .andExpect(jsonPath("$.saldo").value(100.00));
        mvc.perform(patch("/api/pedidos/{id}/pagamentos/{pagamentoId}/estornar",
                        pedido.getId(), pagamentoId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"responsavelId\":" + admin.getId() + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PAGAMENTO_JA_ESTORNADO"));
    }

    @Test
    void validaValorPermissaoEpertencimentoDoPagamento() throws Exception {
        mvc.perform(post("/api/pedidos/{id}/pagamentos", pedido.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("0.001", admin.getId())))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/pedidos/{id}/pagamentos", pedido.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("1.00", atendimento.getId())))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/pedidos/{id}/pagamentos/{pagamentoId}/estornar",
                        pedido.getId(), Long.MAX_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"responsavelId\":" + admin.getId() + "}"))
                .andExpect(status().isNotFound());

        Cliente outroCliente = clientes.save(new Cliente("Outro cliente", "83900000001", null));
        Colaborador outroAtendente = colaboradores.save(
                new Colaborador("Outro atendimento", Perfil.ATENDIMENTO));
        Pedido outroPedido = new Pedido(outroCliente, outroAtendente, Canal.values()[0],
                LocalDate.now().plusDays(7));
        outroPedido.adicionarItem("Outra encomenda", 1, "Unidade", new BigDecimal("10.00"));
        outroPedido.confirmar();
        var pagamentoDeOutroPedido = outroPedido.registrarPagamento(
                new BigDecimal("5.00"),
                br.edu.uniesp.sige.model.FormaPagamento.PIX,
                admin);
        outroPedido = pedidos.saveAndFlush(outroPedido);
        mvc.perform(patch("/api/pedidos/{id}/pagamentos/{pagamentoId}/estornar",
                        pedido.getId(), pagamentoDeOutroPedido.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"responsavelId\":" + admin.getId() + "}"))
                .andExpect(status().isNotFound());

        admin.desativar();
        colaboradores.saveAndFlush(admin);
        mvc.perform(post("/api/pedidos/{id}/pagamentos", pedido.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("1.00", admin.getId())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/pedidos/{id}/financeiro", pedido.getId()))
                .andExpect(jsonPath("$.totalPago").value(0.00));
    }

    private long registrar(String valor) throws Exception {
        var response = mvc.perform(post("/api/pedidos/{id}/pagamentos", pedido.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(valor, admin.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estornado").value(false))
                .andReturn().getResponse();
        JsonNode node = json.readTree(response.getContentAsString());
        assertThat(node.hasNonNull("id"))
                .as("payment response body: %s", response.getContentAsString())
                .isTrue();
        assertThat(node.get("valor").decimalValue()).isEqualByComparingTo(new BigDecimal(valor));
        assertThat(response.getHeader("Location"))
                .endsWith("/api/pedidos/" + pedido.getId() + "/pagamentos/" + node.get("id").asLong());
        return node.get("id").asLong();
    }

    private static String body(String valor, Long responsavelId) {
        return "{\"valor\":" + valor + ",\"forma\":\"PIX\",\"responsavelId\":" + responsavelId + "}";
    }
}
