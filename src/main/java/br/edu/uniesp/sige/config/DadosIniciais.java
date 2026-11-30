package br.edu.uniesp.sige.config;

import br.edu.uniesp.sige.model.Cliente;
import br.edu.uniesp.sige.model.Colaborador;
import br.edu.uniesp.sige.model.Perfil;
import br.edu.uniesp.sige.repository.ClienteRepository;
import br.edu.uniesp.sige.repository.ColaboradorRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Popula clientes e colaboradores de exemplo quando o banco está vazio,
 * já que ainda não há endpoints para esses cadastros. Desative com sige.seed=false.
 */
@Component
@ConditionalOnProperty(name = "sige.seed", havingValue = "true", matchIfMissing = true)
class DadosIniciais implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DadosIniciais.class);
    private final ClienteRepository clientes;
    private final ColaboradorRepository colaboradores;

    DadosIniciais(ClienteRepository clientes, ColaboradorRepository colaboradores) {
        this.clientes = clientes;
        this.colaboradores = colaboradores;
    }

    @Override
    public void run(String... args) {
        if (clientes.count() == 0) {
            clientes.save(new Cliente("Maria Souza", "83999990001", "maria@exemplo.com"));
            clientes.save(new Cliente("João Lima", "83999990002", null));
        }
        if (colaboradores.count() == 0) {
            colaboradores.save(new Colaborador("Ana (Atendimento)", Perfil.ATENDIMENTO));
            colaboradores.save(new Colaborador("Bruno (Produção)", Perfil.PRODUCAO));
            colaboradores.save(new Colaborador("Carla (Administração)", Perfil.ADMINISTRACAO));
            colaboradores.save(new Colaborador("Diego (Entrega)", Perfil.ENTREGA));
            colaboradores.save(new Colaborador("Eva (Proprietária)", Perfil.PROPRIETARIO));
        }
        clientes.findAll().forEach(c -> log.info("Cliente {} -> {}", c.getId(), c.getNome()));
        colaboradores.findAll().forEach(c -> log.info("Colaborador {} -> {} [{}]", c.getId(), c.getNome(), c.getPerfil()));
    }
}
