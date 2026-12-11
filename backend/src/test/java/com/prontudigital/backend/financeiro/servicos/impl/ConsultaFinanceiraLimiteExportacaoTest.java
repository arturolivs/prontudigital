package com.prontudigital.backend.financeiro.servicos.impl;

import com.prontudigital.backend.autenticacao.seguranca.UsuarioContexto;
import com.prontudigital.backend.autenticacao.servicos.UsuarioService;
import com.prontudigital.backend.financeiro.dto.FiltroLancamentos;
import com.prontudigital.backend.financeiro.excecoes.LancamentoInvalidoException;
import com.prontudigital.backend.financeiro.repositorios.LancamentoFinanceiroRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * O teto da exportacao: gerar 5000 linhas para testar no H2 seria lento, entao
 * aqui o repositorio informa um total acima do limite.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ConsultaFinanceiraServiceImpl.extrato() - limite da exportacao")
class ConsultaFinanceiraLimiteExportacaoTest {

    @Mock private LancamentoFinanceiroRepository repository;
    @Mock private UsuarioContexto usuarioContexto;
    @Mock private UsuarioService usuarioService;

    @Test
    @DisplayName("recorte acima do limite e recusado, nao truncado")
    void recusaAcimaDoLimite() {
        int limite = ConsultaFinanceiraServiceImpl.LIMITE_EXPORTACAO;
        when(repository.buscar(any(), any(), any(), any(), any(), anyBoolean(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, limite), limite + 1L));

        ConsultaFinanceiraServiceImpl service = new ConsultaFinanceiraServiceImpl(
                repository, usuarioContexto, new LancamentoFinanceiroMapper(usuarioService));

        FiltroLancamentos filtro = FiltroLancamentos.doAdmin(
                LocalDate.of(2020, 1, 1), LocalDate.of(2026, 12, 31), null, null, null, null);

        assertThrows(LancamentoInvalidoException.class, () -> service.extrato(filtro));
    }
}
