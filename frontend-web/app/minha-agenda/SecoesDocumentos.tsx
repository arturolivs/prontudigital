'use client'

import { useState, useEffect, useCallback, ReactNode } from 'react'
import { AlertCircle, FileText, Pill, Download } from 'lucide-react'
import { prescricaoAPI } from '@/lib/prescricao.service'
import { atestadoAPI } from '@/lib/atestado.service'
import { MENSAGENS, mensagemErro } from '@/lib/mensagens'
import { useNotificacao } from '@/contexts/ToastContext'
import { Prescricao, ROTULO_TIPO_PRESCRICAO } from '@/tipos/prescricao'
import { Atestado, ROTULO_TIPO_ATESTADO } from '@/tipos/atestado'

const formatarData = (iso: string): string =>
  new Date(iso).toLocaleDateString('pt-BR', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  })

/** Carrega uma lista do prontuário do paciente, com estado de erro/loading. */
function useListaPaciente<T extends { criadoEm: string }>(
  pacienteUuid: string | null,
  carregar: (uuid: string) => Promise<T[]>,
  mensagemPadrao: string,
) {
  const [itens, setItens] = useState<T[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const buscar = useCallback(async () => {
    if (!pacienteUuid) return
    try {
      setLoading(true)
      setError(null)
      const data = await carregar(pacienteUuid)
      setItens(
        [...data].sort(
          (a, b) =>
            new Date(b.criadoEm).getTime() - new Date(a.criadoEm).getTime(),
        ),
      )
    } catch (err) {
      setError(mensagemErro(err, mensagemPadrao))
    } finally {
      setLoading(false)
    }
  }, [pacienteUuid, carregar, mensagemPadrao])

  useEffect(() => {
    buscar()
  }, [buscar])

  return { itens, loading, error, buscar }
}

function EstadoLista({
  loading,
  error,
  vazio,
  textoCarregando,
  textoVazio,
  icone,
  onRetry,
  children,
}: {
  loading: boolean
  error: string | null
  vazio: boolean
  textoCarregando: string
  textoVazio: string
  icone: ReactNode
  onRetry: () => void
  children: ReactNode
}) {
  if (loading) {
    return (
      <div className="ma-estado">
        <div className="ma-spinner" />
        <p>{textoCarregando}</p>
      </div>
    )
  }
  if (error) {
    return (
      <div className="ma-estado ma-estado-erro">
        <AlertCircle size={40} strokeWidth={1.5} />
        <p>{error}</p>
        <button className="ma-retry-btn" onClick={onRetry}>
          Tentar novamente
        </button>
      </div>
    )
  }
  if (vazio) {
    return (
      <div className="ma-estado">
        {icone}
        <p>{textoVazio}</p>
      </div>
    )
  }
  return <div className="ma-lista">{children}</div>
}

/** Botão "Abrir PDF", com estado de carregamento enquanto baixa. */
function BotaoPdf({
  abrir,
  mensagemErroPadrao,
}: {
  abrir: () => Promise<void>
  mensagemErroPadrao: string
}) {
  const { exibirNotificacao } = useNotificacao()
  const [abrindo, setAbrindo] = useState(false)
  return (
    <button
      className="ma-doc-pdf"
      disabled={abrindo}
      onClick={async () => {
        setAbrindo(true)
        try {
          await abrir()
        } catch (err) {
          exibirNotificacao(
            mensagemErro(err, mensagemErroPadrao),
            'error',
            6000,
          )
        } finally {
          setAbrindo(false)
        }
      }}
    >
      <Download size={13} strokeWidth={2.5} />
      {abrindo ? 'Abrindo…' : 'Abrir PDF'}
    </button>
  )
}

function Campo({ rotulo, valor }: { rotulo: string; valor?: ReactNode }) {
  if (valor == null || valor === '') return null
  return (
    <div className="ma-doc-campo">
      <span className="ma-doc-campo-rotulo">{rotulo}</span>
      <span className="ma-doc-campo-valor">{valor}</span>
    </div>
  )
}

export function SecaoPrescricoes({
  pacienteUuid,
}: {
  pacienteUuid: string | null
}) {
  const { itens, loading, error, buscar } = useListaPaciente<Prescricao>(
    pacienteUuid,
    prescricaoAPI.listar,
    MENSAGENS.erro.carregarPrescricoes,
  )

  return (
    <EstadoLista
      loading={loading}
      error={error}
      vazio={itens.length === 0}
      textoCarregando="Carregando suas prescrições..."
      textoVazio="Você ainda não tem prescrições."
      icone={
        <Pill
          size={48}
          strokeWidth={1}
          style={{ color: 'var(--color-neutral-300)' }}
        />
      }
      onRetry={buscar}
    >
      {itens.map(p => (
        <article key={p.uuid} className="ma-doc">
          <div className="ma-doc-topo">
            <span className="ma-doc-tipo">
              <Pill size={12} strokeWidth={2.5} />
              {ROTULO_TIPO_PRESCRICAO[p.tipo] ?? p.tipo}
            </span>
            <time className="ma-doc-data" dateTime={p.criadoEm}>
              {formatarData(p.criadoEm)}
            </time>
          </div>
          <h3 className="ma-doc-titulo">{p.descricao}</h3>
          <div className="ma-doc-campos">
            <Campo rotulo="Como usar" valor={p.posologia} />
            <Campo rotulo="Frequência" valor={p.frequencia} />
            <Campo rotulo="Duração" valor={p.duracao} />
          </div>
          {p.orientacoes && <p className="ma-doc-obs">{p.orientacoes}</p>}
          <div className="ma-doc-rodape">
            <span className="ma-doc-autor" />
            {pacienteUuid && (
              <BotaoPdf
                abrir={() => prescricaoAPI.baixarPdf(pacienteUuid, p.uuid)}
                mensagemErroPadrao={MENSAGENS.erro.baixarPrescricao}
              />
            )}
          </div>
        </article>
      ))}
    </EstadoLista>
  )
}

export function SecaoAtestados({
  pacienteUuid,
}: {
  pacienteUuid: string | null
}) {
  const { itens, loading, error, buscar } = useListaPaciente<Atestado>(
    pacienteUuid,
    atestadoAPI.listar,
    MENSAGENS.erro.carregarAtestados,
  )

  return (
    <EstadoLista
      loading={loading}
      error={error}
      vazio={itens.length === 0}
      textoCarregando="Carregando seus atestados..."
      textoVazio="Você ainda não tem atestados."
      icone={
        <FileText
          size={48}
          strokeWidth={1}
          style={{ color: 'var(--color-neutral-300)' }}
        />
      }
      onRetry={buscar}
    >
      {itens.map(a => (
        <article key={a.uuid} className="ma-doc">
          <div className="ma-doc-topo">
            <span className="ma-doc-tipo ma-doc-tipo-atestado">
              <FileText size={12} strokeWidth={2.5} />
              {ROTULO_TIPO_ATESTADO[a.tipo] ?? a.tipo}
            </span>
            <time className="ma-doc-data" dateTime={a.criadoEm}>
              {formatarData(a.criadoEm)}
            </time>
          </div>
          <h3 className="ma-doc-titulo">
            {a.tipo === 'AFASTAMENTO'
              ? `Atestado de afastamento${a.diasAfastamento ? ` — ${a.diasAfastamento} ${a.diasAfastamento === 1 ? 'dia' : 'dias'}` : ''}`
              : 'Atestado de comparecimento'}
          </h3>
          <div className="ma-doc-campos">
            <Campo rotulo="CID" valor={a.cid} />
          </div>
          {a.observacoes && <p className="ma-doc-obs">{a.observacoes}</p>}
          <div className="ma-doc-rodape">
            <span className="ma-doc-autor">
              {a.nomeProfissional ? `Emitido por ${a.nomeProfissional}` : ''}
            </span>
            {pacienteUuid && (
              <BotaoPdf
                abrir={() => atestadoAPI.baixarPdf(pacienteUuid, a.uuid)}
                mensagemErroPadrao={MENSAGENS.erro.baixarAtestado}
              />
            )}
          </div>
        </article>
      ))}
    </EstadoLista>
  )
}
