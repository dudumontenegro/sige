package br.edu.uniesp.sige.exception;

import org.springframework.http.HttpStatus;

public class ProducaoException extends RuntimeException {
    private final HttpStatus status;
    private final String codigo;

    public ProducaoException(HttpStatus status, String codigo, String mensagem, Throwable causa) {
        super(mensagem, causa);
        this.status = status;
        this.codigo = codigo;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCodigo() {
        return codigo;
    }
}
