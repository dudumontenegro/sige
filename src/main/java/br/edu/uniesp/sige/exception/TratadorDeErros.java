package br.edu.uniesp.sige.exception;

import br.edu.uniesp.sige.dto.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class TratadorDeErros {

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ResponseEntity<ApiError> naoEncontrado(RecursoNaoEncontradoException e, HttpServletRequest req) {
        return erro(HttpStatus.NOT_FOUND, "RECURSO_NAO_ENCONTRADO", e.getMessage(), req, Map.of());
    }

    @ExceptionHandler(OperacaoNaoPermitidaException.class)
    ResponseEntity<ApiError> naoPermitida(OperacaoNaoPermitidaException e, HttpServletRequest req) {
        return erro(HttpStatus.FORBIDDEN, "OPERACAO_NAO_PERMITIDA", e.getMessage(), req, Map.of());
    }

    @ExceptionHandler(RegraDeNegocioException.class)
    ResponseEntity<ApiError> regra(RegraDeNegocioException e, HttpServletRequest req) {
        return erro(HttpStatus.CONFLICT, e.getCodigo(), e.getMessage(), req, Map.of());
    }

    @ExceptionHandler(IllegalStateException.class)
    ResponseEntity<ApiError> regraDeNegocio(IllegalStateException e, HttpServletRequest req) {
        return erro(HttpStatus.CONFLICT, "REGRA_DE_NEGOCIO", e.getMessage(), req, Map.of());
    }

    @ExceptionHandler({IllegalArgumentException.class, InvalidRequestException.class, ArithmeticException.class})
    ResponseEntity<ApiError> dadoInvalido(RuntimeException e, HttpServletRequest req) {
        return erro(HttpStatus.BAD_REQUEST, "REQUISICAO_INVALIDA", e.getMessage(), req, Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> validacao(MethodArgumentNotValidException e, HttpServletRequest req) {
        Map<String, String> campos = e.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(f -> f.getField(), f -> f.getDefaultMessage(),
                        (a, b) -> a, LinkedHashMap::new));
        return erro(HttpStatus.BAD_REQUEST, "VALIDACAO", "Dados da requisição inválidos", req, campos);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ApiError> formato(Exception e, HttpServletRequest req) {
        return erro(HttpStatus.BAD_REQUEST, "JSON_OU_PARAMETRO_INVALIDO",
                "Verifique o JSON, enums e formatos de data (yyyy-MM-dd)", req, Map.of());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<ApiError> concorrencia(OptimisticLockingFailureException e, HttpServletRequest req) {
        return erro(HttpStatus.CONFLICT, "CONFLITO_CONCORRENTE",
                "O registro foi alterado por outra operação; tente novamente", req, Map.of());
    }

    private static ResponseEntity<ApiError> erro(HttpStatus status, String codigo, String mensagem,
                                                  HttpServletRequest req, Map<String, String> campos) {
        ApiError body = new ApiError(status.value(), codigo, mensagem, req.getRequestURI(), Instant.now(), campos);
        return ResponseEntity.status(status).body(body);
    }
}
