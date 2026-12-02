package br.edu.uniesp.sige.service;

import br.edu.uniesp.sige.dto.ClienteRequest;
import br.edu.uniesp.sige.dto.ClienteResponse;
import br.edu.uniesp.sige.exception.RecursoNaoEncontradoException;
import br.edu.uniesp.sige.model.Cliente;
import br.edu.uniesp.sige.repository.ClienteRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ClienteService {
    private final ClienteRepository clientes;

    public ClienteService(ClienteRepository clientes) { this.clientes = clientes; }

    public ClienteResponse cadastrar(ClienteRequest req) {
        return ClienteResponse.de(clientes.save(new Cliente(req.nome(), req.telefone(), req.email())));
    }

    @Transactional(readOnly = true)
    public ClienteResponse buscar(Long id) { return ClienteResponse.de(cliente(id)); }

    @Transactional(readOnly = true)
    public List<ClienteResponse> listar(String nome, String telefone) {
        return clientes.buscarPorContato(nome, telefone).stream().map(ClienteResponse::de).toList();
    }

    public ClienteResponse atualizar(Long id, ClienteRequest req) {
        Cliente cliente = cliente(id);
        cliente.atualizarContato(req.nome(), req.telefone(), req.email());
        return ClienteResponse.de(clientes.save(cliente));
    }

    private Cliente cliente(Long id) {
        return clientes.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Cliente", id));
    }
}
