package com.prontudigital.backend.financeiro.dto;

import com.prontudigital.backend.financeiro.excecoes.LancamentoInvalidoException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("FiltroLancamentos")
class FiltroLancamentosTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 12, 1);
    private static final LocalDate FIM = LocalDate.of(2026, 12, 31);

    @ParameterizedTest(name = "vinculo \"{0}\" = todos")
    @NullAndEmptySource
    @ValueSource(strings = {"TODOS", "todos", "  TODOS "})
    void todos(String vinculo) {
        FiltroLancamentos f = FiltroLancamentos.doAdmin(INICIO, FIM, null, null, null, vinculo);

        assertFalse(f.somenteClinica());
        assertNull(f.profissionalUuid());
    }

    @Test
    @DisplayName("CLINICA filtra so lancamentos sem profissional")
    void clinica() {
        FiltroLancamentos f = FiltroLancamentos.doAdmin(INICIO, FIM, null, null, null, "clinica");

        assertTrue(f.somenteClinica());
        assertNull(f.profissionalUuid());
    }

    @Test
    @DisplayName("uuid filtra o profissional")
    void profissional() {
        UUID uuid = UUID.randomUUID();
        FiltroLancamentos f = FiltroLancamentos.doAdmin(INICIO, FIM, null, null, null, uuid.toString());

        assertFalse(f.somenteClinica());
        assertEquals(uuid, f.profissionalUuid());
    }

    @Test
    @DisplayName("vinculo que nao e TODOS, CLINICA nem uuid: 422")
    void vinculoInvalido() {
        assertThrows(LancamentoInvalidoException.class,
                () -> FiltroLancamentos.doAdmin(INICIO, FIM, null, null, null, "fulano"));
    }

    @Test
    @DisplayName("fim antes do inicio: 422")
    void periodoInvertido() {
        assertThrows(LancamentoInvalidoException.class,
                () -> FiltroLancamentos.doAdmin(FIM, INICIO, null, null, null, null));
    }

    @Test
    @DisplayName("periodo de um dia e valido")
    void umDia() {
        assertDoesNotThrow(() -> FiltroLancamentos.doAdmin(INICIO, INICIO, null, null, null, null));
    }

    @Test
    @DisplayName("RN08: o filtro do profissional fixa o vinculo nele")
    void doProfissional() {
        UUID eu = UUID.randomUUID();
        FiltroLancamentos f = FiltroLancamentos.doProfissional(INICIO, FIM, null, null, null, eu);

        assertEquals(eu, f.profissionalUuid());
        assertFalse(f.somenteClinica());
    }

    @Test
    @DisplayName("RN08: filtro do profissional sem profissional e erro de programacao, nunca 'todos'")
    void doProfissionalSemUuid() {
        assertThrows(IllegalArgumentException.class,
                () -> FiltroLancamentos.doProfissional(INICIO, FIM, null, null, null, null));
    }
}
