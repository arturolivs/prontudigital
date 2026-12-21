package com.prontudigital.backend.financeiro.excecoes;

import com.prontudigital.backend.compartilhado.excecoes.ExcecaoBase;
import com.prontudigital.backend.compartilhado.mensagens.Mensagens;

public class LancamentoNaoEncontradoException extends ExcecaoBase {
    public LancamentoNaoEncontradoException() {
        super(Mensagens.get("financeiro.lancamento.nao-encontrado"));
    }
}
