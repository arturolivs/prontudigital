package com.prontudigital.backend.financeiro.servicos.impl;

import com.prontudigital.backend.autenticacao.dto.UsuarioDTO;
import com.prontudigital.backend.autenticacao.excecoes.UsuarioNaoEncontradoException;
import com.prontudigital.backend.autenticacao.seguranca.UsuarioContexto;
import com.prontudigital.backend.autenticacao.servicos.UsuarioService;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroRequestDTO;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroResponseDTO;
import com.prontudigital.backend.financeiro.entidades.LancamentoFinanceiro;
import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;
import com.prontudigital.backend.financeiro.excecoes.LancamentoInvalidoException;
import com.prontudigital.backend.financeiro.excecoes.LancamentoNaoEncontradoException;
import com.prontudigital.backend.financeiro.repositorios.LancamentoFinanceiroRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("LancamentoFinanceiroServiceImpl (RF23/RF24, RN05/RN10)")
class LancamentoFinanceiroServiceImplTest {

    private static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");
    private static final Clock RELOGIO =
            Clock.fixed(Instant.parse("2026-12-11T13:00:00Z"), ZONA);
    private static final LocalDateTime AGORA = LocalDateTime.now(RELOGIO);

    private static final UUID ADMIN_UUID = UUID.randomUUID();
    private static final UUID OUTRO_ADMIN_UUID = UUID.randomUUID();
    private static final UUID PROFISSIONAL_UUID = UUID.randomUUID();
    private static final UUID LANCAMENTO_UUID = UUID.randomUUID();

    @Mock private LancamentoFinanceiroRepository repository;
    @Mock private UsuarioService usuarioService;
    @Mock private UsuarioContexto usuarioContexto;

    private LancamentoFinanceiroServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new LancamentoFinanceiroServiceImpl(
                repository, usuarioService, usuarioContexto, RELOGIO,
                new LancamentoFinanceiroMapper(usuarioService));

        when(usuarioContexto.getUsuarioAtual()).thenReturn(usuario(ADMIN_UUID, "Admin", "ADMIN", true));
        when(usuarioService.buscarPorUuid(ADMIN_UUID))
                .thenReturn(usuario(ADMIN_UUID, "Admin", "ADMIN", true));
        when(usuarioService.buscarPorUuid(OUTRO_ADMIN_UUID))
                .thenReturn(usuario(OUTRO_ADMIN_UUID, "Outro Admin", "ADMIN", true));
        when(usuarioService.buscarPorUuid(PROFISSIONAL_UUID))
                .thenReturn(usuario(PROFISSIONAL_UUID, "Enf. Maria", "PROFISSIONAL", true));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private static UsuarioDTO usuario(UUID uuid, String nome, String perfil, boolean ativo) {
        return UsuarioDTO.builder()
                .uuid(uuid)
                .nomeCompleto(nome)
                .perfis(Set.of(perfil))
                .ativo(ativo)
                .build();
    }

    private static LancamentoFinanceiroRequestDTO pedido(UUID profissionalUuid) {
        return LancamentoFinanceiroRequestDTO.builder()
                .tipo(TipoLancamento.ENTRADA)
                .categoria(CategoriaLancamento.ATENDIMENTO)
                .descricao("  Curativo - paciente X  ")
                .valor(new BigDecimal("150.00"))
                .dataLancamento(LocalDate.of(2026, 12, 10))
                .formaPagamento(FormaPagamento.PIX)
                .profissionalUuid(profissionalUuid)
                .build();
    }

    private static LancamentoFinanceiro existente(UUID profissionalUuid) {
        return LancamentoFinanceiro.builder()
                .id(1L)
                .uuid(LANCAMENTO_UUID)
                .tipo(TipoLancamento.SAIDA)
                .categoria(CategoriaLancamento.ALUGUEL)
                .descricao("Aluguel novembro")
                .valor(new BigDecimal("2000.00"))
                .dataLancamento(LocalDate.of(2026, 11, 5))
                .formaPagamento(FormaPagamento.DINHEIRO)
                .profissionalUuid(profissionalUuid)
                .criadoPor(OUTRO_ADMIN_UUID)
                .criadoEm(AGORA.minusDays(30))
                .build();
    }

    private LancamentoFinanceiro salvo() {
        ArgumentCaptor<LancamentoFinanceiro> captor = ArgumentCaptor.forClass(LancamentoFinanceiro.class);
        verify(repository).save(captor.capture());
        return captor.getValue();
    }

    // =========================================================
    @Nested
    @DisplayName("criar() (RF23)")
    class Criar {

        @Test
        @DisplayName("sem profissional, o lancamento e da clinica e o autor vem do token")
        void criaLancamentoDaClinica() {
            LancamentoFinanceiroResponseDTO resposta = service.criar(pedido(null));

            LancamentoFinanceiro l = salvo();
            assertNull(l.getProfissionalUuid());
            assertTrue(l.isDaClinica());
            assertEquals(ADMIN_UUID, l.getCriadoPor());
            assertEquals("Curativo - paciente X", l.getDescricao());
            assertEquals(new BigDecimal("150.00"), l.getValor());
            assertNull(l.getAtualizadoPor());
            assertNull(l.getExcluidoEm());

            assertNull(resposta.nomeProfissional());
            assertEquals("Admin", resposta.nomeCriadoPor());
            verify(usuarioService, never()).buscarPorUuid(PROFISSIONAL_UUID);
        }

        @Test
        @DisplayName("vincula a um profissional ativo")
        void criaLancamentoDoProfissional() {
            LancamentoFinanceiroResponseDTO resposta = service.criar(pedido(PROFISSIONAL_UUID));

            assertEquals(PROFISSIONAL_UUID, salvo().getProfissionalUuid());
            assertEquals("Enf. Maria", resposta.nomeProfissional());
        }

        @Test
        @DisplayName("RN05: recusa usuario inexistente")
        void recusaProfissionalInexistente() {
            UUID fantasma = UUID.randomUUID();
            when(usuarioService.buscarPorUuid(fantasma))
                    .thenThrow(new UsuarioNaoEncontradoException(fantasma));

            assertThrows(LancamentoInvalidoException.class, () -> service.criar(pedido(fantasma)));
            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("RN05: recusa usuario sem perfil PROFISSIONAL")
        void recusaPaciente() {
            UUID paciente = UUID.randomUUID();
            when(usuarioService.buscarPorUuid(paciente))
                    .thenReturn(usuario(paciente, "Paciente", "PACIENTE", true));

            assertThrows(LancamentoInvalidoException.class, () -> service.criar(pedido(paciente)));
            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("RN05: recusa profissional inativo")
        void recusaProfissionalInativo() {
            UUID inativo = UUID.randomUUID();
            when(usuarioService.buscarPorUuid(inativo))
                    .thenReturn(usuario(inativo, "Ex-funcionaria", "PROFISSIONAL", false));

            assertThrows(LancamentoInvalidoException.class, () -> service.criar(pedido(inativo)));
            verify(repository, never()).save(any());
        }
    }

    // =========================================================
    @Nested
    @DisplayName("atualizar() (RF24)")
    class Atualizar {

        @Test
        @DisplayName("aplica os campos e registra quem alterou e quando, sem tocar no criador")
        void registraAuditoria() {
            when(repository.findByUuid(LANCAMENTO_UUID)).thenReturn(Optional.of(existente(null)));

            LancamentoFinanceiroResponseDTO resposta =
                    service.atualizar(LANCAMENTO_UUID, pedido(PROFISSIONAL_UUID));

            LancamentoFinanceiro l = salvo();
            assertEquals(TipoLancamento.ENTRADA, l.getTipo());
            assertEquals(CategoriaLancamento.ATENDIMENTO, l.getCategoria());
            assertEquals(PROFISSIONAL_UUID, l.getProfissionalUuid());
            assertEquals(OUTRO_ADMIN_UUID, l.getCriadoPor());
            assertEquals(ADMIN_UUID, l.getAtualizadoPor());
            assertEquals(AGORA, l.getAtualizadoEm());

            assertEquals("Outro Admin", resposta.nomeCriadoPor());
            assertEquals("Admin", resposta.nomeAtualizadoPor());
        }

        @Test
        @DisplayName("mantendo o mesmo profissional, aceita mesmo que ele esteja inativo hoje")
        void naoRevalidaVinculoInalterado() {
            UUID inativo = UUID.randomUUID();
            when(usuarioService.buscarPorUuid(inativo))
                    .thenReturn(usuario(inativo, "Ex-funcionaria", "PROFISSIONAL", false));
            when(repository.findByUuid(LANCAMENTO_UUID)).thenReturn(Optional.of(existente(inativo)));

            assertDoesNotThrow(() -> service.atualizar(LANCAMENTO_UUID, pedido(inativo)));
        }

        @Test
        @DisplayName("trocando para um profissional inativo, recusa")
        void revalidaVinculoAlterado() {
            UUID inativo = UUID.randomUUID();
            when(usuarioService.buscarPorUuid(inativo))
                    .thenReturn(usuario(inativo, "Ex-funcionaria", "PROFISSIONAL", false));
            when(repository.findByUuid(LANCAMENTO_UUID)).thenReturn(Optional.of(existente(null)));

            assertThrows(LancamentoInvalidoException.class,
                    () -> service.atualizar(LANCAMENTO_UUID, pedido(inativo)));
            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("lancamento inexistente ou excluido: 404")
        void naoEncontrado() {
            when(repository.findByUuid(LANCAMENTO_UUID)).thenReturn(Optional.empty());

            assertThrows(LancamentoNaoEncontradoException.class,
                    () -> service.atualizar(LANCAMENTO_UUID, pedido(null)));
        }
    }

    // =========================================================
    @Nested
    @DisplayName("excluir() (RN10)")
    class Excluir {

        @Test
        @DisplayName("exclusao logica: grava autor e momento, nao apaga")
        void exclusaoLogica() {
            when(repository.findByUuid(LANCAMENTO_UUID)).thenReturn(Optional.of(existente(null)));

            service.excluir(LANCAMENTO_UUID);

            LancamentoFinanceiro l = salvo();
            assertEquals(ADMIN_UUID, l.getExcluidoPor());
            assertEquals(AGORA, l.getExcluidoEm());
            verify(repository, never()).delete(any());
            verify(repository, never()).deleteById(any());
        }

        @Test
        @DisplayName("lancamento inexistente ou ja excluido: 404")
        void naoEncontrado() {
            when(repository.findByUuid(LANCAMENTO_UUID)).thenReturn(Optional.empty());

            assertThrows(LancamentoNaoEncontradoException.class, () -> service.excluir(LANCAMENTO_UUID));
        }
    }

    // =========================================================
    @Nested
    @DisplayName("buscar()")
    class Buscar {

        @Test
        @DisplayName("autor removido do sistema aparece como Indisponivel")
        void autorRemovido() {
            LancamentoFinanceiro l = existente(null);
            UUID removido = UUID.randomUUID();
            l.setCriadoPor(removido);
            when(usuarioService.buscarPorUuid(removido))
                    .thenThrow(new UsuarioNaoEncontradoException(removido));
            when(repository.findByUuid(LANCAMENTO_UUID)).thenReturn(Optional.of(l));

            LancamentoFinanceiroResponseDTO resposta = service.buscar(LANCAMENTO_UUID);

            assertEquals("Indisponivel", resposta.nomeCriadoPor());
            assertEquals(new BigDecimal("2000.00"), resposta.valor());
        }
    }
}
