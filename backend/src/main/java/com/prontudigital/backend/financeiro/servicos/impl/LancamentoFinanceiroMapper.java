package com.prontudigital.backend.financeiro.servicos.impl;

import com.prontudigital.backend.autenticacao.excecoes.UsuarioNaoEncontradoException;
import com.prontudigital.backend.autenticacao.servicos.UsuarioService;
import com.prontudigital.backend.compartilhado.mensagens.Mensagens;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroResponseDTO;
import com.prontudigital.backend.financeiro.entidades.LancamentoFinanceiro;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Converte lancamentos em DTO, resolvendo os nomes dos usuarios envolvidos.
 *
 * <p>O lancamento guarda so uuids. Cada {@link Nomes} resolve cada usuario uma
 * vez: uma pagina com 20 lancamentos do mesmo profissional faz uma busca, nao
 * vinte. Usuario removido aparece como "Indisponivel" — o historico
 * financeiro sobrevive a ele.
 */
@Component
@RequiredArgsConstructor
public class LancamentoFinanceiroMapper {

    private final UsuarioService usuarioService;

    /** Cache de nomes de uma operacao. Nao compartilhar entre requisicoes. */
    public Nomes novosNomes() {
        return new Nomes();
    }

    public LancamentoFinanceiroResponseDTO toResponse(LancamentoFinanceiro l) {
        return toResponse(l, novosNomes());
    }

    public LancamentoFinanceiroResponseDTO toResponse(LancamentoFinanceiro l, Nomes nomes) {
        return LancamentoFinanceiroResponseDTO.builder()
                .uuid(l.getUuid())
                .tipo(l.getTipo())
                .categoria(l.getCategoria())
                .descricao(l.getDescricao())
                .valor(l.getValor())
                .dataLancamento(l.getDataLancamento())
                .formaPagamento(l.getFormaPagamento())
                .profissionalUuid(l.getProfissionalUuid())
                .nomeProfissional(nomes.de(l.getProfissionalUuid()))
                .criadoPor(l.getCriadoPor())
                .nomeCriadoPor(nomes.de(l.getCriadoPor()))
                .criadoEm(l.getCriadoEm())
                .atualizadoPor(l.getAtualizadoPor())
                .nomeAtualizadoPor(nomes.de(l.getAtualizadoPor()))
                .atualizadoEm(l.getAtualizadoEm())
                .build();
    }

    public final class Nomes {

        private final Map<UUID, Optional<String>> cache = new HashMap<>();

        private Nomes() {}

        /** Nome do usuario; nulo se o uuid for nulo; "Indisponivel" se ele nao existe mais. */
        public String de(UUID uuid) {
            if (uuid == null) {
                return null;
            }
            return cache.computeIfAbsent(uuid, this::buscar)
                    .orElseGet(() -> Mensagens.get("financeiro.usuario-indisponivel"));
        }

        private Optional<String> buscar(UUID uuid) {
            try {
                return Optional.ofNullable(usuarioService.buscarPorUuid(uuid).nomeCompleto());
            } catch (UsuarioNaoEncontradoException e) {
                return Optional.empty();
            }
        }
    }
}
