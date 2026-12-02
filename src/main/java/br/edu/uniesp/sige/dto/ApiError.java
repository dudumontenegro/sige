package br.edu.uniesp.sige.dto;

import java.time.Instant;
import java.util.Map;

public record ApiError(int status, String codigo, String mensagem, String caminho,
                       Instant timestamp, Map<String, String> campos) {}
