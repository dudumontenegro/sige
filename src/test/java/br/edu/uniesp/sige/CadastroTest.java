package br.edu.uniesp.sige;

import br.edu.uniesp.sige.model.Cliente;
import br.edu.uniesp.sige.model.Colaborador;
import br.edu.uniesp.sige.model.Perfil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CadastroTest {
    @Test
    void clienteValidaContatoEPermiteAtualizacao() {
        Cliente cliente = new Cliente(" Ana Silva ", " 83999990000 ", " ana@example.com ");
        assertEquals("Ana Silva", cliente.getNome());
        assertEquals("83999990000", cliente.getTelefone());
        assertEquals("ana@example.com", cliente.getEmail());

        cliente.atualizarContato("Ana Souza", "83888880000", null);
        assertEquals("Ana Souza", cliente.getNome());
        assertNull(cliente.getEmail());
    }

    @Test
    void nomeVazioNaoPodeSerCadastrado() {
        assertThrows(IllegalArgumentException.class,
                () -> new Cliente("  ", "83999990000", null));
        assertThrows(IllegalArgumentException.class,
                () -> new Colaborador("", Perfil.ADMINISTRACAO));
    }

    @Test
    void colaboradorPodeAlterarPerfilERetornarAtivoOuInativo() {
        Colaborador colaborador = new Colaborador("Maria", Perfil.ATENDIMENTO);
        colaborador.alterarPerfil(Perfil.ADMINISTRACAO);
        colaborador.desativar();
        assertEquals(Perfil.ADMINISTRACAO, colaborador.getPerfil());
        assertFalse(colaborador.isAtivo());

        colaborador.reativar();
        assertTrue(colaborador.isAtivo());
    }
}
