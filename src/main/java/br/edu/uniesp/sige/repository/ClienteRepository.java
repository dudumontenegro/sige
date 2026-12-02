package br.edu.uniesp.sige.repository;

import br.edu.uniesp.sige.model.Cliente;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {
    @Query("select c from Cliente c where (:nome is null or lower(c.nome) like lower(concat('%', :nome, '%'))) "
            + "and (:telefone is null or c.telefone like concat('%', :telefone, '%'))")
    List<Cliente> buscarPorContato(@Param("nome") String nome, @Param("telefone") String telefone);
}
