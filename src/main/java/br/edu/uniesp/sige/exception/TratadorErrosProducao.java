package br.edu.uniesp.sige.exception;

import br.edu.uniesp.sige.controller.MaterialController;
import br.edu.uniesp.sige.controller.ProducaoController;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Order(0)
@RestControllerAdvice(assignableTypes = {MaterialController.class, ProducaoController.class})
public class TratadorErrosProducao {
    private static final Logger LOG = LoggerFactory.getLogger(TratadorErrosProducao.class);

    record ApiError(int status, String codigo, String mensagem, String caminho, Instant timestamp,
                    Map<String, String> campos) {}

    @ExceptionHandler(ProducaoException.class)
    ResponseEntity<ApiError> regra(ProducaoException e, HttpServletRequest request) {
        return erro(e.getStatus(), e.getCodigo(), e.getMessage(), request, Map.of());
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ResponseEntity<ApiError> ausente(RecursoNaoEncontradoException e, HttpServletRequest request) {
        return erro(HttpStatus.NOT_FOUND, "RECURSO_NAO_ENCONTRADO", e.getMessage(), request, Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> campos(MethodArgumentNotValidException e, HttpServletRequest request) {
        Map<String, String> campos = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors()
                .forEach(campo -> campos.putIfAbsent(campo.getField(), campo.getDefaultMessage()));
        return camposInvalidos(request, campos);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    ResponseEntity<ApiError> parametros(HandlerMethodValidationException e, HttpServletRequest request) {
        Map<String, String> campos = new LinkedHashMap<>();
        e.getParameterValidationResults().forEach(resultado -> {
            if (resultado instanceof ParameterErrors erros) {
                erros.getFieldErrors().forEach(campo ->
                        campos.putIfAbsent(campo.getField(), campo.getDefaultMessage()));
            } else {
                resultado.getResolvableErrors().forEach(erro ->
                        campos.putIfAbsent(resultado.getMethodParameter().getParameterName(), erro.getDefaultMessage()));
            }
        });
        return camposInvalidos(request, campos);
    }

    private static ResponseEntity<ApiError> camposInvalidos(HttpServletRequest request, Map<String, String> campos) {
        return erro(HttpStatus.BAD_REQUEST, "CAMPOS_INVALIDOS", "Verifique os campos informados.", request, campos);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ApiError> formato(HttpServletRequest request) {
        return erro(HttpStatus.BAD_REQUEST, "REQUISICAO_INVALIDA", "Verifique o JSON e os parâmetros.", request, Map.of());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<ApiError> concorrencia(HttpServletRequest request) {
        return erro(HttpStatus.CONFLICT, "CONFLITO_CONCORRENCIA",
                "O pedido foi alterado por outra operação. Tente novamente.", request, Map.of());
    }

    @ExceptionHandler(RuntimeException.class)
    ResponseEntity<ApiError> inesperado(RuntimeException e, HttpServletRequest request) {
        LOG.error("Falha inesperada em {} {}", request.getMethod(), request.getRequestURI(), e);
        return erro(HttpStatus.INTERNAL_SERVER_ERROR, "ERRO_INTERNO", "Falha inesperada.", request, Map.of());
    }

    private static ResponseEntity<ApiError> erro(HttpStatus status, String codigo, String mensagem,
                                                  HttpServletRequest request, Map<String, String> campos) {
        return ResponseEntity.status(status)
                .body(new ApiError(status.value(), codigo, mensagem, request.getRequestURI(), Instant.now(), campos));
    }
}
