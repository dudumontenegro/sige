package br.edu.uniesp.sige;
import br.edu.uniesp.sige.model.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PedidoTest {
    final Colaborador admin=new Colaborador("Admin",Perfil.PROPRIETARIO);
    Pedido pedido() { Pedido p=new Pedido(new Cliente("Cliente","123",null),admin,Canal.WHATSAPP,LocalDate.now().plusDays(5)); p.adicionarItem("Caneca",2,"Azul",new BigDecimal("25")); p.confirmar(); return p; }
    @Test void entregaExigeQuitacao() { Pedido p=pedido(); p.concluirConferencia(admin); p.iniciarProducao(admin); p.finalizarProducao(admin); assertThrows(IllegalStateException.class,()->p.entregar(admin)); p.registrarPagamento(new BigDecimal("50"),FormaPagamento.PIX,admin); p.entregar(admin); assertEquals(StatusPedido.ENTREGUE,p.getStatus()); }
    @Test void alteracaoExigeCiencia() { Pedido p=pedido(); var a=p.solicitarAlteracao(p.getItens().getFirst(),admin,"Verde",3,new BigDecimal("25"),p.getPrazoEntrega()); p.aprovarAlteracao(a,admin); p.concluirConferencia(admin); assertThrows(IllegalStateException.class,()->p.iniciarProducao(admin)); p.registrarCiencia(a,admin); p.iniciarProducao(admin); assertEquals(new BigDecimal("75.00"),p.total()); }
    @Test void materialIndisponivelBloqueia() { Pedido p=pedido(); var n=p.adicionarMaterial(new Material("Tinta","ml"),BigDecimal.TEN); assertThrows(IllegalStateException.class,()->p.concluirConferencia(admin)); p.conferirMaterial(n,true,admin); p.concluirConferencia(admin); p.iniciarProducao(admin); }
    @Test void pagamentoExcedenteBloqueado() { Pedido p=pedido(); assertThrows(IllegalStateException.class,()->p.registrarPagamento(new BigDecimal("51"),FormaPagamento.PIX,admin)); }
    @Test void perfilErradoLancaExcecaoDeAutorizacao() { Pedido p=pedido(); Colaborador producao=new Colaborador("Prod",Perfil.PRODUCAO); assertThrows(ColaboradorNaoAutorizadoException.class,()->p.solicitarAlteracao(p.getItens().getFirst(),producao,"Verde",1,BigDecimal.ONE,p.getPrazoEntrega())); }
    @Test void cienciaNaoAprovaAlteracao() { Pedido p=pedido(); var a=p.solicitarAlteracao(p.getItens().getFirst(),admin,"Verde",3,new BigDecimal("25"),p.getPrazoEntrega()); assertThrows(IllegalStateException.class,()->p.registrarCiencia(a,admin)); assertEquals(StatusAlteracao.PENDENTE,a.getStatus()); assertEquals("Azul",p.getItens().getFirst().getEspecificacao()); }
}
