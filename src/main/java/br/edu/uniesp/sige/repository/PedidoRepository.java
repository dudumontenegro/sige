package br.edu.uniesp.sige.repository;

import br.edu.uniesp.sige.model.Pedido;
import br.edu.uniesp.sige.model.StatusPedido;
import java.time.LocalDate;
import java.util.EnumSet;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PedidoRepository extends JpaRepository<Pedido, Long>, JpaSpecificationExecutor<Pedido> {

    /** Filtros combináveis da listagem; parâmetros nulos são ignorados. */
    final class Filtros {
        private Filtros() {}

        public static Specification<Pedido> status(StatusPedido status) {
            return (root, query, cb) -> status == null ? null : cb.equal(root.get("status"), status);
        }

        public static Specification<Pedido> cliente(Long clienteId) {
            return (root, query, cb) -> clienteId == null ? null : cb.equal(root.get("cliente").get("id"), clienteId);
        }

        public static Specification<Pedido> prazoDe(LocalDate de) {
            return (root, query, cb) -> de == null ? null : cb.greaterThanOrEqualTo(root.get("prazoEntrega"), de);
        }

        public static Specification<Pedido> prazoAte(LocalDate ate) {
            return (root, query, cb) -> ate == null ? null : cb.lessThanOrEqualTo(root.get("prazoEntrega"), ate);
        }

        /** Atrasado = prazo vencido e pedido ainda em aberto (mesma regra de Pedido.estaAtrasado). */
        public static Specification<Pedido> atrasado(Boolean atrasado, LocalDate hoje) {
            return (root, query, cb) -> {
                if (atrasado == null) return null;
                var encerrado = root.get("status").in(EnumSet.of(StatusPedido.ENTREGUE, StatusPedido.CANCELADO));
                var vencido = cb.and(cb.lessThan(root.get("prazoEntrega"), hoje), cb.not(encerrado));
                return atrasado ? vencido : cb.not(vencido);
            };
        }
    }
}
