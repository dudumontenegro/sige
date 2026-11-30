package br.edu.uniesp.sige;
import br.edu.uniesp.sige.model.*;
import br.edu.uniesp.sige.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import jakarta.persistence.EntityManager;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest @Transactional
class PersistenciaTest {
 @Autowired ClienteRepository clientes; @Autowired ColaboradorRepository colaboradores; @Autowired PedidoRepository pedidos; @Autowired MaterialRepository materiais; @Autowired EntityManager em;
 @Test void persisteAgregado() { var c=clientes.save(new Cliente("Teste","123",null)); var a=colaboradores.save(new Colaborador("Admin",Perfil.PROPRIETARIO)); var m=materiais.save(new Material("Tinta","ml")); var p=new Pedido(c,a,Canal.PRESENCIAL,LocalDate.now().plusDays(2)); p.adicionarItem("Caneca",1,"Branca",BigDecimal.TEN); p.confirmar(); p.adicionarMaterial(m,BigDecimal.ONE); p.registrarPagamento(BigDecimal.TEN,FormaPagamento.PIX,a); var alt=p.solicitarAlteracao(p.getItens().getFirst(),a,"Azul",1,BigDecimal.TEN,p.getPrazoEntrega()); p.aprovarAlteracao(alt,a); p.registrarCiencia(alt,a); Long id=pedidos.saveAndFlush(p).getId(); em.clear(); var salvo=pedidos.findById(id).orElseThrow(); assertEquals(1,salvo.getItens().size()); assertEquals(1,salvo.getMateriais().size()); assertEquals(1,salvo.getAlteracoes().size()); assertEquals(0,salvo.saldo().signum()); }
}
