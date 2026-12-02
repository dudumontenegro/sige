package br.edu.uniesp.sige.exception;

public class InvalidRequestException extends RuntimeException {
    public InvalidRequestException(String mensagem) { super(mensagem); }
}
