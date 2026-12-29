'use client'

import { useCallback, useEffect, useState } from 'react'
import { Plus, Wallet } from 'lucide-react'
import ModalConfirmacao from '@/components/ModalConfirmacao'
import BotoesExportacao from '@/components/Financeiro/BotoesExportacao'
import CartoesTotais from '@/components/Financeiro/CartoesTotais'
import FiltrosFinanceiro, {
  OpcaoProfissional,
} from '@/components/Financeiro/FiltrosFinanceiro'
import ModalLancamento from '@/components/Financeiro/ModalLancamento'
import PaginacaoTabela, { tamanhoDaPagina } from '@/components/PaginacaoTabela'
import ResumoFinanceiro from '@/components/Financeiro/ResumoFinanceiro'
import TabelaLancamentos from '@/components/Financeiro/TabelaLancamentos'
import '@/components/Financeiro/Financeiro.css'
import { useNotificacao } from '@/contexts/ToastContext'
import { financeiroAPI } from '@/lib/financeiro.service'
import {
  formatarDataISO,
  primeiroDiaDoMesLocal,
  ultimoDiaDoMesLocal,
} from '@/lib/financeiro-ui'
import { formatarMoeda } from '@/lib/mascaras'
import { MENSAGENS, mensagemErro } from '@/lib/mensagens'
import { usuariosAPI } from '@/lib/usuario.service'
import {
  FiltrosFinanceiro as Filtros,
  LancamentoFinanceiro,
  ListagemFinanceira,
  ResumoFinanceiro as Resumo,
  VINCULO_TODOS,
} from '@/tipos/financeiro'

/** Livro-caixa: 20 por página de início, como antes do seletor. */
const ITENS_POR_PAGINA_INICIAL = 20

const filtrosIniciais = (): Filtros => ({
  inicio: primeiroDiaDoMesLocal(),
  fim: ultimoDiaDoMesLocal(),
  vinculo: VINCULO_TODOS,
})

/**
 * RF23–RF26 — gestão financeira do ADMIN.
 *
 * O acesso já é restrito pelo layout de /dashboard (ROLE_ADMIN) e, de fato,
 * pelo backend (RN07). Os filtros editados só valem depois de "Filtrar": a
 * lista, os cartões e o resumo sempre descrevem o mesmo recorte.
 */
export default function FinanceiroPage() {
  const { exibirNotificacao } = useNotificacao()

  const [rascunho, setRascunho] = useState<Filtros>(filtrosIniciais)
  const [filtros, setFiltros] = useState<Filtros>(filtrosIniciais)
  // Página a partir de 0, como no backend.
  const [pagina, setPagina] = useState(0)
  const [itensPorPagina, setItensPorPagina] = useState(ITENS_POR_PAGINA_INICIAL)

  const [listagem, setListagem] = useState<ListagemFinanceira | null>(null)
  const [resumo, setResumo] = useState<Resumo | null>(null)
  const [carregando, setCarregando] = useState(true)

  const [profissionais, setProfissionais] = useState<OpcaoProfissional[]>([])
  const [profissionaisAtivos, setProfissionaisAtivos] = useState<
    OpcaoProfissional[]
  >([])

  const [modalAberto, setModalAberto] = useState(false)
  const [editando, setEditando] = useState<LancamentoFinanceiro | null>(null)
  const [excluindo, setExcluindo] = useState<LancamentoFinanceiro | null>(null)

  // O filtro lista todos os profissionais, inclusive inativos: o histórico
  // deles continua consultável. O modal só oferece os ativos (RN05).
  useEffect(() => {
    usuariosAPI
      .listarUsuarios(0, 200)
      .then(pagina => {
        const lista = pagina.content
          .filter(u => u.perfis?.includes('PROFISSIONAL'))
          .sort((a, b) => a.nomeCompleto.localeCompare(b.nomeCompleto, 'pt-BR'))
        setProfissionais(
          lista.map(u => ({ uuid: u.uuid, nome: u.nomeCompleto })),
        )
        setProfissionaisAtivos(
          lista
            .filter(u => u.ativo)
            .map(u => ({ uuid: u.uuid, nome: u.nomeCompleto })),
        )
      })
      .catch(() =>
        exibirNotificacao(MENSAGENS.erro.carregarProfissionais, 'error'),
      )
  }, [exibirNotificacao])

  const carregar = useCallback(async () => {
    setCarregando(true)
    try {
      const [dadosListagem, dadosResumo] = await Promise.all([
        financeiroAPI.listar(filtros, pagina, tamanhoDaPagina(itensPorPagina)),
        financeiroAPI.resumo(filtros),
      ])
      setListagem(dadosListagem)
      setResumo(dadosResumo)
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
    // Novo objeto mesmo com os mesmos valores: "Filtrar" sempre recarrega.
    setFiltros({ ...rascunho })
  }

  const abrirNovo = () => {
    setEditando(null)
    setModalAberto(true)
  }

  const abrirEdicao = (l: LancamentoFinanceiro) => {
    setEditando(l)
    setModalAberto(true)
  }

  const fecharModal = () => {
    setModalAberto(false)
    setEditando(null)
  }

  const aoSalvar = () => {
    fecharModal()
    carregar()
  }

  const confirmarExclusao = async () => {
    if (!excluindo) return
    const alvo = excluindo
    setExcluindo(null)
    try {
      await financeiroAPI.excluir(alvo.uuid)
      exibirNotificacao(MENSAGENS.sucesso.lancamentoExcluido, 'success')
      // Se era o último item da página, volta uma página.
      if (listagem && listagem.content.length === 1 && pagina > 0) {
        setPagina(pagina - 1)
      } else {
        carregar()
      }
    } catch (err) {
      exibirNotificacao(
        mensagemErro(err, MENSAGENS.erro.excluirLancamento),
        'error',
        6000,
      )
    }
  }

  return (
    <div className="fin-container">
      <header className="fin-cabecalho">
        <div className="fin-titulo">
          <Wallet size={22} strokeWidth={2} />
          <div>
            <h1>Financeiro</h1>
            <p>
              Livro-caixa da clínica · {formatarDataISO(filtros.inicio)} a{' '}
              {formatarDataISO(filtros.fim)}
            </p>
          </div>
        </div>
        <button className="fin-btn-primario" onClick={abrirNovo}>
          <Plus size={16} strokeWidth={2} />
          Novo lançamento
        </button>
      </header>

      <FiltrosFinanceiro
        valor={rascunho}
        onChange={setRascunho}
        onAplicar={aplicarFiltros}
        carregando={carregando}
        profissionais={profissionais}
      />

      <CartoesTotais
        totais={listagem?.totais ?? null}
        carregando={carregando}
      />

      <section className="fin-painel">
        <div className="fin-painel-cabecalho">
          <h2 className="fin-painel-titulo">Lançamentos</h2>
          {/* Exporta o recorte aplicado — o que está na tela —, não o rascunho. */}
          <BotoesExportacao
            onExportar={formato => financeiroAPI.exportar(filtros, formato)}
            desabilitado={carregando || !listagem?.totalElements}
          />
        </div>
        {listagem ? (
          <>
            <TabelaLancamentos
              lancamentos={listagem.content}
              mostrarVinculo
              onEditar={abrirEdicao}
              onExcluir={setExcluindo}
            />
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

      {resumo && <ResumoFinanceiro resumo={resumo} />}

      {modalAberto && (
        <ModalLancamento
          lancamento={editando}
          profissionais={profissionaisAtivos}
          onFechar={fecharModal}
          onSalvo={aoSalvar}
        />
      )}

      {excluindo && (
        <ModalConfirmacao
          titulo="Excluir lançamento"
          mensagem={`Excluir "${excluindo.descricao}" (${formatarMoeda(
            excluindo.valor,
          )})? Ele sai das listas e dos totais, mas fica registrado para auditoria.`}
          textoBotaoConfirmar="Excluir"
          onConfirmar={confirmarExclusao}
          onCancelar={() => setExcluindo(null)}
        />
      )}
    </div>
  )
}
