package br.edu.uniesp.sige.repository;
import br.edu.uniesp.sige.model.Cliente;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ClienteRepository extends JpaRepository<Cliente, Long> {}
