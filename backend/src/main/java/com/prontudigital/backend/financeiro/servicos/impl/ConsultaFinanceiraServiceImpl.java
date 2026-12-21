package com.prontudigital.backend.financeiro.servicos.impl;

import com.prontudigital.backend.autenticacao.dto.UsuarioDTO;
import com.prontudigital.backend.autenticacao.seguranca.UsuarioContexto;
import com.prontudigital.backend.compartilhado.mensagens.Mensagens;
import com.prontudigital.backend.financeiro.dto.ExtratoFinanceiro;
import com.prontudigital.backend.financeiro.dto.FiltroLancamentos;
import com.prontudigital.backend.financeiro.excecoes.LancamentoInvalidoException;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroResponseDTO;
import com.prontudigital.backend.financeiro.dto.ListagemFinanceiraDTO;
import com.prontudigital.backend.financeiro.dto.ResumoFinanceiroDTO;
import com.prontudigital.backend.financeiro.dto.ResumoFinanceiroDTO.PorFormaPagamento;
import com.prontudigital.backend.financeiro.dto.ResumoFinanceiroDTO.PorVinculo;
import com.prontudigital.backend.financeiro.dto.TotaisFinanceirosDTO;
import com.prontudigital.backend.financeiro.entidades.LancamentoFinanceiro;
import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;
import com.prontudigital.backend.financeiro.repositorios.LancamentoFinanceiroRepository;
import com.prontudigital.backend.financeiro.repositorios.SomaPorForma;
import com.prontudigital.backend.financeiro.repositorios.SomaPorProfissional;
import com.prontudigital.backend.financeiro.repositorios.SomaPorTipo;
import com.prontudigital.backend.financeiro.servicos.ConsultaFinanceiraService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Collator;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * RF25-RF27 — consultas do modulo financeiro.
 *
 * <p>Os totais sao somados no banco sobre o filtro inteiro, nunca sobre a
 * pagina carregada. O escopo do profissional (RN08) e imposto aqui: a unica
 * entrada dele e {@link #listarMeus}, que nao recebe vinculo.
 */
@Service
@RequiredArgsConstructor
public class ConsultaFinanceiraServiceImpl implements ConsultaFinanceiraService {

    /** Teto de itens por pagina: a lista e de tela, nao de exportacao (RF28). */
    static final int TAMANHO_MAXIMO_PAGINA = 100;

    /**
     * Teto de linhas num arquivo exportado. Um ano de livro-caixa de uma
     * clinica cabe com folga; acima disso o PDF fica inutil e pesado em
     * memoria, e o certo e estreitar o periodo.
     */
    static final int LIMITE_EXPORTACAO = 5_000;

    private final LancamentoFinanceiroRepository repository;
    private final UsuarioContexto usuarioContexto;
    private final LancamentoFinanceiroMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public ListagemFinanceiraDTO listar(FiltroLancamentos filtro, Pageable pageable) {
        Page<LancamentoFinanceiro> pagina = repository.buscar(
                filtro.inicio(), filtro.fim(), filtro.tipo(), filtro.categoria(),
                filtro.formaPagamento(), filtro.somenteClinica(), filtro.profissionalUuid(),
                paginacao(pageable));

        LancamentoFinanceiroMapper.Nomes nomes = mapper.novosNomes();
        Page<LancamentoFinanceiroResponseDTO> dtos = pagina.map(l -> mapper.toResponse(l, nomes));

        return ListagemFinanceiraDTO.de(dtos, totais(filtro));
    }

    @Override
    @Transactional(readOnly = true)
    public ListagemFinanceiraDTO listarMeus(LocalDate inicio, LocalDate fim, TipoLancamento tipo,
                                            CategoriaLancamento categoria, FormaPagamento formaPagamento,
                                            Pageable pageable) {
        UsuarioDTO usuario = usuarioContexto.getUsuarioAtual();
        FiltroLancamentos filtro = FiltroLancamentos.doProfissional(
                inicio, fim, tipo, categoria, formaPagamento, usuario.uuid());
        return listar(filtro, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public ExtratoFinanceiro extrato(FiltroLancamentos filtro) {
        Page<LancamentoFinanceiro> todos = repository.buscar(
                filtro.inicio(), filtro.fim(), filtro.tipo(), filtro.categoria(),
                filtro.formaPagamento(), filtro.somenteClinica(), filtro.profissionalUuid(),
                PageRequest.of(0, LIMITE_EXPORTACAO));

        if (todos.getTotalElements() > LIMITE_EXPORTACAO) {
            throw new LancamentoInvalidoException(Mensagens.get(
                    "financeiro.exportacao.limite", LIMITE_EXPORTACAO, todos.getTotalElements()));
        }

        LancamentoFinanceiroMapper.Nomes nomes = mapper.novosNomes();
        List<LancamentoFinanceiroResponseDTO> linhas = todos.getContent().stream()
                .map(l -> mapper.toResponse(l, nomes))
                .toList();

        return new ExtratoFinanceiro(filtro, linhas, totais(filtro));
    }

    @Override
    @Transactional(readOnly = true)
    public ResumoFinanceiroDTO resumir(FiltroLancamentos filtro) {
        return new ResumoFinanceiroDTO(
                filtro.inicio(),
                filtro.fim(),
                totais(filtro),
                porFormaPagamento(filtro),
                porVinculo(filtro));
    }

    // ── agregacoes ───────────────────────────────────────────────

    private TotaisFinanceirosDTO totais(FiltroLancamentos f) {
        List<SomaPorTipo> somas = repository.somarPorTipo(
                f.inicio(), f.fim(), f.tipo(), f.categoria(),
                f.formaPagamento(), f.somenteClinica(), f.profissionalUuid());

        Acumulador acc = new Acumulador();
        somas.forEach(s -> acc.somar(s.tipo(), s.total()));
        return acc.totais();
    }

    /** Uma linha por forma de pagamento, na ordem do enum, inclusive as zeradas. */
    private List<PorFormaPagamento> porFormaPagamento(FiltroLancamentos f) {
        Map<FormaPagamento, Acumulador> porForma = new EnumMap<>(FormaPagamento.class);
        Arrays.stream(FormaPagamento.values()).forEach(forma -> porForma.put(forma, new Acumulador()));

        for (SomaPorForma s : repository.somarPorFormaPagamento(
                f.inicio(), f.fim(), f.tipo(), f.categoria(),
                f.formaPagamento(), f.somenteClinica(), f.profissionalUuid())) {
            porForma.get(s.formaPagamento()).somar(s.tipo(), s.total());
        }

        return porForma.entrySet().stream()
                .map(e -> new PorFormaPagamento(e.getKey(), e.getValue().totais()))
                .toList();
    }

    /**
     * Clinica (geral) primeiro e sempre presente (RF26 pede a linha separada);
     * depois cada profissional com lancamento no recorte, por nome.
     */
    private List<PorVinculo> porVinculo(FiltroLancamentos f) {
        Acumulador clinica = new Acumulador();
        Map<UUID, Acumulador> profissionais = new LinkedHashMap<>();

        for (SomaPorProfissional s : repository.somarPorProfissional(
                f.inicio(), f.fim(), f.tipo(), f.categoria(),
                f.formaPagamento(), f.somenteClinica(), f.profissionalUuid())) {
            Acumulador acc = s.profissionalUuid() == null
                    ? clinica
                    : profissionais.computeIfAbsent(s.profissionalUuid(), u -> new Acumulador());
            acc.somar(s.tipo(), s.total());
        }

        LancamentoFinanceiroMapper.Nomes nomes = mapper.novosNomes();
        Collator collator = Collator.getInstance(Locale.of("pt", "BR"));

        List<PorVinculo> linhas = new ArrayList<>();
        linhas.add(new PorVinculo(null, Mensagens.get("financeiro.vinculo.clinica"), true, clinica.totais()));
        profissionais.entrySet().stream()
                .map(e -> new PorVinculo(e.getKey(), nomes.de(e.getKey()), false, e.getValue().totais()))
                .sorted(Comparator.comparing(PorVinculo::nome, collator))
                .forEach(linhas::add);
        return linhas;
    }

    /**
     * So pagina e tamanho do cliente; a ordem e fixa na consulta. Aceitar
     * {@code sort} livre deixaria um nome de campo errado virar erro 500.
     */
    private Pageable paginacao(Pageable pageable) {
        int tamanho = Math.min(Math.max(pageable.getPageSize(), 1), TAMANHO_MAXIMO_PAGINA);
        return PageRequest.of(Math.max(pageable.getPageNumber(), 0), tamanho);
    }

    /** Soma entradas e saidas de um grupo. */
    private static final class Acumulador {
        private BigDecimal entradas = BigDecimal.ZERO;
        private BigDecimal saidas = BigDecimal.ZERO;

        void somar(TipoLancamento tipo, BigDecimal total) {
            if (total == null) {
                return;
            }
            if (tipo == TipoLancamento.ENTRADA) {
                entradas = entradas.add(total);
            } else {
                saidas = saidas.add(total);
            }
        }

        TotaisFinanceirosDTO totais() {
            return TotaisFinanceirosDTO.de(entradas, saidas);
        }
    }
}
