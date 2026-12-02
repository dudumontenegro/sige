package br.edu.uniesp.sige.exception;

public class RegraDeNegocioException extends RuntimeException {
    private final String codigo;

    public RegraDeNegocioException(String codigo, String mensagem) {
        super(mensagem);
        this.codigo = codigo;
    }

    public String getCodigo() { return codigo; }
}
