'use client'

import { useState, useEffect, useCallback, useMemo, CSSProperties } from 'react'
import { historicoAPI } from '../../../../lib/historico.service'
import { MENSAGENS, mensagemErro } from '@/lib/mensagens'
// A timeline reaproveita a barra de topo, os estados vazios e os botões dos
// painéis de anexos/prescrições/atestados, que moram no CSS compartilhado.
import '@/components/PainelProntuario/PainelProntuario.css'
import {
  HistoricoItem,
  ROTULO_TIPO,
  CLASSE_TIPO,
  formatarDataHora,
} from '@/tipos/historico'
import {
  Fluxo,
  montarGrafo,
  ehAvaliacaoRaiz,
  rotuloAvaliacao,
  rotuloTratamentos,
} from './grafoHistorico'

/** Largura de cada coluna do grafo, em px (espelha --hist-col-w no CSS). */
const LARGURA_COLUNA = 16

const estiloColuna = (coluna: number) =>
  ({ '--hist-col': coluna }) as CSSProperties

export default function AbaHistorico({
  pacienteUuid,
}: {
  pacienteUuid: string
}) {
  const [itens, setItens] = useState<HistoricoItem[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  // Fluxo (avaliação) destacado: os demais itens ficam esmaecidos.
  const [fluxoFocado, setFluxoFocado] = useState<string | null>(null)

  const grafo = useMemo(() => montarGrafo(itens), [itens])

  const fetchHistorico = useCallback(async () => {
    try {
      setLoading(true)
      setError(null)
      const data = await historicoAPI.listar(pacienteUuid)
      setItens(data)
      setFluxoFocado(null)
    } catch (err) {
      setError(mensagemErro(err, MENSAGENS.erro.carregarHistorico))
    } finally {
      setLoading(false)
    }
  }, [pacienteUuid])

  useEffect(() => {
    fetchHistorico()
  }, [fetchHistorico])

  return (
    <div className="pront-aba">
      <div className="anx-toolbar">
        <div>
          <h2 className="anx-titulo">Histórico clínico</h2>
          <span className="anx-hint">
            Linha do tempo de atendimentos, evoluções, prescrições e anexos
          </span>
        </div>
      </div>

      {loading && (
        <div className="pront-estado">
          <div className="pnl-spinner" />
          <p>Carregando histórico...</p>
        </div>
      )}

      {error && !loading && (
        <div className="pront-estado pront-estado-erro">
          <p>{error}</p>
          <button
            className="presc-btn presc-btn-secundario"
            onClick={fetchHistorico}
          >
            Tentar novamente
          </button>
        </div>
      )}

      {!loading && !error && itens.length === 0 && (
        <div className="pront-estado">
          <p>Nenhum registro clínico para este paciente ainda.</p>
        </div>
      )}

      {!loading && !error && itens.length > 0 && (
        <>
          {grafo.fluxos.size > 0 && (
            <p className="hist-legenda">
              Cada cor é um fluxo de atendimento: a <strong>avaliação</strong>{' '}
              abre o ramo e os tratamentos, evoluções e prescrições vinculados a
              ela seguem na mesma linha. Clique na etiqueta da avaliação para
              destacar o fluxo.
            </p>
          )}
          <ol
            className="hist-timeline"
            style={
              {
                '--hist-grafo-w': `${grafo.totalColunas * LARGURA_COLUNA}px`,
              } as CSSProperties
            }
          >
            {itens.map((item, i) => {
              const fluxo = item.avaliacaoUuid
                ? grafo.fluxos.get(item.avaliacaoUuid)
                : undefined
              const raiz = ehAvaliacaoRaiz(item)
              const esmaecido =
                fluxoFocado != null && item.avaliacaoUuid !== fluxoFocado
              return (
                <li
                  key={`${item.tipo}-${item.referenciaUuid ?? i}-${item.data}`}
                  className={`hist-item${esmaecido ? ' hist-item-esmaecido' : ''}`}
                >
                  <GrafoLinha
                    linha={i}
                    ultima={i === itens.length - 1}
                    fluxosAtivos={grafo.fluxosPorLinha[i]}
                    fluxo={fluxo}
                    raiz={raiz}
                  />
                  <div
                    className={`hist-card${fluxo ? ` hist-card-fluxo hist-cor-${fluxo.cor}` : ''}${raiz ? ' hist-card-raiz' : ''}`}
                  >
                    <div className="hist-card-topo">
                      <div className="hist-etiquetas">
                        <span
                          className={`hist-badge hist-badge-${CLASSE_TIPO[item.tipo]}`}
                        >
                          {raiz
                            ? 'Avaliação'
                            : fluxo && item.tipo === 'AGENDAMENTO'
                              ? 'Tratamento'
                              : ROTULO_TIPO[item.tipo]}
                        </span>
                        {fluxo && (
                          <button
                            type="button"
                            className={`hist-vinculo hist-cor-${fluxo.cor}`}
                            aria-pressed={fluxoFocado === fluxo.avaliacaoUuid}
                            title={
                              fluxoFocado === fluxo.avaliacaoUuid
                                ? 'Mostrar todos os registros'
                                : 'Destacar este fluxo de atendimento'
                            }
                            onClick={() =>
                              setFluxoFocado(atual =>
                                atual === fluxo.avaliacaoUuid
                                  ? null
                                  : fluxo.avaliacaoUuid,
                              )
                            }
                          >
                            <span className="hist-vinculo-ponto" />
                            {raiz
                              ? rotuloTratamentos(fluxo.totalTratamentos)
                              : rotuloAvaliacao(fluxo)}
                          </button>
                        )}
                      </div>
                      <time className="hist-data" dateTime={item.data}>
                        {formatarDataHora(item.data)}
                      </time>
                    </div>
                    <p className="hist-titulo" title={item.titulo}>
                      {item.titulo}
                    </p>
                    {item.descricao && (
                      <p className="hist-descricao">{item.descricao}</p>
                    )}
                  </div>
                </li>
              )
            })}
          </ol>
        </>
      )}
    </div>
  )
}

/**
 * Fatia do grafo de uma linha da timeline: tronco (itens sem fluxo), ramos dos
 * fluxos que passam por ela, a ligação tronco → ramo na avaliação e o marcador.
 */
function GrafoLinha({
  linha,
  ultima,
  fluxosAtivos,
  fluxo,
  raiz,
}: {
  linha: number
  ultima: boolean
  fluxosAtivos: Fluxo[]
  fluxo: Fluxo | undefined
  raiz: boolean
}) {
  return (
    <div className="hist-grafo" aria-hidden="true">
      {!(linha === 0 && ultima) && (
        <span
          className={`hist-ramo hist-ramo-tronco${linha === 0 ? ' hist-ramo-inicio' : ''}${ultima ? ' hist-ramo-fim' : ''}`}
          style={estiloColuna(0)}
        />
      )}
      {fluxosAtivos
        .filter(f => f.inicio !== f.fim)
        .map(f => (
          <span
            key={f.avaliacaoUuid}
            className={`hist-ramo hist-cor-${f.cor}${linha === f.inicio ? ' hist-ramo-inicio' : ''}${linha === f.fim ? ' hist-ramo-fim' : ''}`}
            style={estiloColuna(f.coluna)}
          />
        ))}
      {fluxo && raiz && (
        <span
          className={`hist-ramo-ligacao hist-cor-${fluxo.cor}`}
          style={estiloColuna(fluxo.coluna)}
        />
      )}
      <span
        className={`hist-no${fluxo ? ` hist-cor-${fluxo.cor}` : ' hist-no-tronco'}${raiz ? ' hist-no-raiz' : ''}`}
        style={estiloColuna(fluxo ? fluxo.coluna : 0)}
      />
    </div>
  )
}
