package br.edu.uniesp.sige.model;

/**
 * Colaborador inativo ou sem o perfil exigido pela operação. Estende IllegalStateException
 * para manter o tratamento atual das rotas que ainda não distinguem autorização de regra de negócio.
 */
public class ColaboradorNaoAutorizadoException extends IllegalStateException {
    public ColaboradorNaoAutorizadoException() {
        super("Colaborador não autorizado");
    }
}
