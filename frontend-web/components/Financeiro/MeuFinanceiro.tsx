'use client'

import { useCallback, useEffect, useState } from 'react'
import BotoesExportacao from './BotoesExportacao'
import CartoesTotais from './CartoesTotais'
import FiltrosFinanceiro from './FiltrosFinanceiro'
import PaginacaoTabela, { tamanhoDaPagina } from '@/components/PaginacaoTabela'
import TabelaLancamentos from './TabelaLancamentos'
import { useNotificacao } from '@/contexts/ToastContext'
import { financeiroAPI } from '@/lib/financeiro.service'
import {
  formatarDataISO,
  primeiroDiaDoMesLocal,
  ultimoDiaDoMesLocal,
} from '@/lib/financeiro-ui'
import { MENSAGENS, mensagemErro } from '@/lib/mensagens'
import {
  FiltrosFinanceiro as Filtros,
  ListagemFinanceira,
} from '@/tipos/financeiro'
import './Financeiro.css'

/** Livro-caixa: 20 por página de início, como antes do seletor. */
const ITENS_POR_PAGINA_INICIAL = 20

const filtrosIniciais = (): Filtros => ({
  inicio: primeiroDiaDoMesLocal(),
  fim: ultimoDiaDoMesLocal(),
})

/**
 * RF27 — financeiro do profissional, no próprio perfil.
 *
 * Somente leitura e sem filtro de vínculo: o backend devolve apenas os
 * lançamentos do usuário do token (RN08). Esconder algo aqui não é a
 * proteção — é só a interface refletindo o que a API já impõe.
 */
export default function MeuFinanceiro() {
  const { exibirNotificacao } = useNotificacao()

  const [rascunho, setRascunho] = useState<Filtros>(filtrosIniciais)
  const [filtros, setFiltros] = useState<Filtros>(filtrosIniciais)
  // Página a partir de 0, como no backend.
  const [pagina, setPagina] = useState(0)
  const [itensPorPagina, setItensPorPagina] = useState(ITENS_POR_PAGINA_INICIAL)
  const [listagem, setListagem] = useState<ListagemFinanceira | null>(null)
  const [carregando, setCarregando] = useState(true)

  const carregar = useCallback(async () => {
    setCarregando(true)
    try {
      setListagem(
        await financeiroAPI.listarMeus(
          filtros,
          pagina,
          tamanhoDaPagina(itensPorPagina),
        ),
      )
    } catch (err) {
      exibirNotificacao(
        mensagemErro(err, MENSAGENS.erro.carregarFinanceiro),
        'error',
        6000,
      )
    } finally {
      setCarregando(false)
    }
  }, [filtros, pagina, itensPorPagina, exibirNotificacao])

  useEffect(() => {
    carregar()
  }, [carregar])

  const aplicarFiltros = () => {
    if (rascunho.fim < rascunho.inicio) {
      exibirNotificacao(MENSAGENS.validacao.periodoInvertido, 'error')
      return
    }
    setPagina(0)
    setFiltros({ ...rascunho })
  }

  return (
    <div className="fin-secao">
      <p className="fin-secao-aviso">
        Lançamentos vinculados a você de {formatarDataISO(filtros.inicio)} a{' '}
        {formatarDataISO(filtros.fim)}. Para corrigir algum, fale com a
        administração da clínica.
      </p>

      <FiltrosFinanceiro
        valor={rascunho}
        onChange={setRascunho}
        onAplicar={aplicarFiltros}
        carregando={carregando}
      />

      <CartoesTotais
        totais={listagem?.totais ?? null}
        carregando={carregando}
      />

      <section className="fin-painel">
        <div className="fin-painel-cabecalho">
          <h2 className="fin-painel-titulo">Meus lançamentos</h2>
          <BotoesExportacao
            onExportar={formato => financeiroAPI.exportarMeus(filtros, formato)}
            desabilitado={carregando || !listagem?.totalElements}
          />
        </div>
        {listagem ? (
          <>
            <TabelaLancamentos lancamentos={listagem.content} />
            <PaginacaoTabela
              pagina={listagem.number + 1}
              totalPaginas={Math.max(1, listagem.totalPages)}
              totalItens={listagem.totalElements}
              itensPorPagina={itensPorPagina}
              tamanhoPagina={listagem.size}
              onMudar={p => setPagina(p - 1)}
              onMudarItensPorPagina={quantidade => {
                setItensPorPagina(quantidade)
                setPagina(0)
              }}
              rotuloItens="lançamentos"
              desabilitada={carregando}
            />
          </>
        ) : (
          <p className="fin-vazio">
            {carregando ? 'Carregando…' : 'Não foi possível carregar.'}
          </p>
        )}
      </section>
    </div>
  )
}
