package com.prontudigital.backend.financeiro.excecoes;

import com.prontudigital.backend.compartilhado.excecoes.ExcecaoBase;

public class LancamentoInvalidoException extends ExcecaoBase {
    public LancamentoInvalidoException(String mensagem) {
        super(mensagem);
    }
}
