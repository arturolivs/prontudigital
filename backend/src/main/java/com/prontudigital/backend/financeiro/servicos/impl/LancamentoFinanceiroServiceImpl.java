package com.prontudigital.backend.financeiro.servicos.impl;

import com.prontudigital.backend.autenticacao.dto.UsuarioDTO;
import com.prontudigital.backend.autenticacao.excecoes.UsuarioNaoEncontradoException;
import com.prontudigital.backend.autenticacao.seguranca.UsuarioContexto;
import com.prontudigital.backend.autenticacao.servicos.UsuarioService;
import com.prontudigital.backend.compartilhado.mensagens.Mensagens;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroRequestDTO;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroResponseDTO;
import com.prontudigital.backend.financeiro.entidades.LancamentoFinanceiro;
import com.prontudigital.backend.financeiro.excecoes.LancamentoInvalidoException;
import com.prontudigital.backend.financeiro.excecoes.LancamentoNaoEncontradoException;
import com.prontudigital.backend.financeiro.repositorios.LancamentoFinanceiroRepository;
import com.prontudigital.backend.financeiro.servicos.LancamentoFinanceiroService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * RF23/RF24 — cadastro de lancamentos pelo ADMIN.
 *
 * <p>Autoria (criado/atualizado/excluido por) sai sempre do usuario
 * autenticado; o payload nem tem esses campos.
 */
@Service
@RequiredArgsConstructor
public class LancamentoFinanceiroServiceImpl implements LancamentoFinanceiroService {

    static final String PERFIL_PROFISSIONAL = "PROFISSIONAL";

    private final LancamentoFinanceiroRepository repository;
    private final UsuarioService usuarioService;
    private final UsuarioContexto usuarioContexto;
    private final Clock clock;

    @Override
    @Transactional
    public LancamentoFinanceiroResponseDTO criar(LancamentoFinanceiroRequestDTO request) {
        UsuarioDTO autor = usuarioContexto.getUsuarioAtual();
        validarProfissional(request.profissionalUuid());

        LancamentoFinanceiro lancamento = LancamentoFinanceiro.builder()
                .criadoPor(autor.uuid())
                .build();
        aplicar(lancamento, request);

        return toResponse(repository.save(lancamento));
    }

    @Override
    @Transactional
    public LancamentoFinanceiroResponseDTO atualizar(UUID uuid, LancamentoFinanceiroRequestDTO request) {
        UsuarioDTO autor = usuarioContexto.getUsuarioAtual();
        LancamentoFinanceiro lancamento = buscarEntidade(uuid);

        // Revalida so se o vinculo mudou: um profissional que deixou a clinica
        // continua dono dos lancamentos antigos, e corrigir a descricao de um
        // deles nao pode exigir que ele volte a estar ativo.
        if (!Objects.equals(lancamento.getProfissionalUuid(), request.profissionalUuid())) {
            validarProfissional(request.profissionalUuid());
        }

        aplicar(lancamento, request);
        lancamento.setAtualizadoPor(autor.uuid());
        lancamento.setAtualizadoEm(LocalDateTime.now(clock));

        return toResponse(repository.save(lancamento));
    }

    @Override
    @Transactional
    public void excluir(UUID uuid) {
        UsuarioDTO autor = usuarioContexto.getUsuarioAtual();
        LancamentoFinanceiro lancamento = buscarEntidade(uuid);

        lancamento.excluir(autor.uuid(), LocalDateTime.now(clock));
        repository.save(lancamento);
    }

    @Override
    @Transactional(readOnly = true)
    public LancamentoFinanceiroResponseDTO buscar(UUID uuid) {
        return toResponse(buscarEntidade(uuid));
    }

    // ── regras ───────────────────────────────────────────────────

    /**
     * RN05: o vinculo e um profissional ativo com perfil PROFISSIONAL, ou
     * nenhum (Clinica geral). Usuario inexistente e erro de dado (422), nao
     * recurso ausente: o recurso da rota e o lancamento.
     */
    private void validarProfissional(UUID profissionalUuid) {
        if (profissionalUuid == null) {
            return;
        }

        UsuarioDTO profissional;
        try {
            profissional = usuarioService.buscarPorUuid(profissionalUuid);
        } catch (UsuarioNaoEncontradoException e) {
            throw new LancamentoInvalidoException(
                    Mensagens.get("financeiro.profissional.inexistente"));
        }

        boolean ehProfissional = profissional.perfis() != null
                && profissional.perfis().contains(PERFIL_PROFISSIONAL);
        if (!ehProfissional) {
            throw new LancamentoInvalidoException(
                    Mensagens.get("financeiro.profissional.sem-perfil"));
        }
        if (!Boolean.TRUE.equals(profissional.ativo())) {
            throw new LancamentoInvalidoException(
                    Mensagens.get("financeiro.profissional.inativo"));
        }
    }

    private LancamentoFinanceiro buscarEntidade(UUID uuid) {
        return repository.findByUuid(uuid)
                .orElseThrow(LancamentoNaoEncontradoException::new);
    }

    private void aplicar(LancamentoFinanceiro lancamento, LancamentoFinanceiroRequestDTO request) {
        lancamento.setTipo(request.tipo());
        lancamento.setCategoria(request.categoria());
        lancamento.setDescricao(request.descricao().trim());
        lancamento.setValor(request.valor());
        lancamento.setDataLancamento(request.dataLancamento());
        lancamento.setFormaPagamento(request.formaPagamento());
        lancamento.setProfissionalUuid(request.profissionalUuid());
    }

    // ── mapeamento ───────────────────────────────────────────────

    private LancamentoFinanceiroResponseDTO toResponse(LancamentoFinanceiro l) {
        Map<UUID, Optional<String>> nomes = new HashMap<>();

        return LancamentoFinanceiroResponseDTO.builder()
                .uuid(l.getUuid())
                .tipo(l.getTipo())
                .categoria(l.getCategoria())
                .descricao(l.getDescricao())
                .valor(l.getValor())
                .dataLancamento(l.getDataLancamento())
                .formaPagamento(l.getFormaPagamento())
                .profissionalUuid(l.getProfissionalUuid())
                .nomeProfissional(nome(l.getProfissionalUuid(), nomes))
                .criadoPor(l.getCriadoPor())
                .nomeCriadoPor(nome(l.getCriadoPor(), nomes))
                .criadoEm(l.getCriadoEm())
                .atualizadoPor(l.getAtualizadoPor())
                .nomeAtualizadoPor(nome(l.getAtualizadoPor(), nomes))
                .atualizadoEm(l.getAtualizadoEm())
                .build();
    }

    /**
     * Nome do usuario, ou "Indisponivel" se ele foi removido: o lancamento
     * guarda so o uuid, e o historico financeiro sobrevive ao usuario.
     */
    private String nome(UUID uuid, Map<UUID, Optional<String>> cache) {
        if (uuid == null) {
            return null;
        }
        return cache.computeIfAbsent(uuid, this::buscarNome)
                .orElseGet(() -> Mensagens.get("financeiro.usuario-indisponivel"));
    }

    private Optional<String> buscarNome(UUID uuid) {
        try {
            return Optional.ofNullable(usuarioService.buscarPorUuid(uuid).nomeCompleto());
        } catch (UsuarioNaoEncontradoException e) {
            return Optional.empty();
        }
    }
}
