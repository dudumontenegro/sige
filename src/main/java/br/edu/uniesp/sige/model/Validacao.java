package br.edu.uniesp.sige.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class Validacao {

    private Validacao() {
    }

    static String texto(String s) {
        if (s == null || s.isBlank()) {
            throw new IllegalArgumentException("Texto obrigatório");
        }
        return s.trim();
    }

    static BigDecimal dinheiro(BigDecimal v) {
        if (v == null || v.signum() < 0) {
            throw new IllegalArgumentException("Valor inválido");
        }
        return v.setScale(2, RoundingMode.UNNECESSARY);
    }

    static void exigir(boolean ok, String mensagem) {
        if (!ok) {
            throw new IllegalStateException(mensagem);
        }
    }
}
