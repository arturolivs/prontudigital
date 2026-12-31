import { HistoricoItem, formatarData } from '@/tipos/historico'

/** Quantidade de cores distintas para os fluxos (avaliação → tratamentos). */
export const TOTAL_CORES_FLUXO = 6

/**
 * Fluxo de atendimento: uma avaliação e tudo o que deriva dela (tratamentos,
 * evoluções, prescrições e anexos). No grafo vira um "ramo", como no git.
 */
export interface Fluxo {
  avaliacaoUuid: string
  /** Coluna do ramo no grafo (0 é o tronco, de itens sem fluxo). */
  coluna: number
  /** Índice 1..TOTAL_CORES_FLUXO da cor do ramo. */
  cor: number
  /** Primeira (mais recente) e última (mais antiga) linha do fluxo. */
  inicio: number
  fim: number
  /** Data da avaliação, quando ela está na linha do tempo. */
  dataAvaliacao: string | null
  totalTratamentos: number
}

export interface GrafoHistorico {
  fluxos: Map<string, Fluxo>
  /** Fluxos ativos (com ramo passando) em cada linha. */
  fluxosPorLinha: Fluxo[][]
  totalColunas: number
}

/** O item é o próprio agendamento de avaliação que origina o fluxo. */
export const ehAvaliacaoRaiz = (item: HistoricoItem): boolean =>
  item.tipo === 'AGENDAMENTO' &&
  item.avaliacaoUuid != null &&
  item.referenciaUuid === item.avaliacaoUuid

/**
 * Distribui os fluxos em colunas, como num grafo de commits: cada avaliação
 * abre um ramo que vai da avaliação (embaixo, mais antiga) até o último item
 * vinculado a ela. Colunas são reaproveitadas quando os ramos não se sobrepõem.
 * Os itens chegam ordenados do mais recente para o mais antigo.
 */
export function montarGrafo(itens: HistoricoItem[]): GrafoHistorico {
  const fluxos = new Map<string, Fluxo>()

  itens.forEach((item, linha) => {
    const uuid = item.avaliacaoUuid
    if (!uuid) return
    let fluxo = fluxos.get(uuid)
    if (!fluxo) {
      fluxo = {
        avaliacaoUuid: uuid,
        coluna: 0,
        cor: 0,
        inicio: linha,
        fim: linha,
        dataAvaliacao: null,
        totalTratamentos: 0,
      }
      fluxos.set(uuid, fluxo)
    }
    fluxo.fim = linha
    if (ehAvaliacaoRaiz(item)) {
      fluxo.dataAvaliacao = item.data
    } else if (item.tipo === 'AGENDAMENTO') {
      fluxo.totalTratamentos++
    }
  })

  // Cores pela ordem cronológica das avaliações: a mais antiga é a cor 1,
  // então a cor de um fluxo não muda quando surgem registros mais novos.
  ;[...fluxos.values()]
    .sort((a, b) => b.fim - a.fim)
    .forEach((f, i) => (f.cor = (i % TOTAL_CORES_FLUXO) + 1))

  // Alocação gulosa de colunas (1..n), de cima para baixo.
  const fimDaColuna: number[] = [] // última linha ocupada por coluna
  ;[...fluxos.values()]
    .sort((a, b) => a.inicio - b.inicio)
    .forEach(f => {
      let c = fimDaColuna.findIndex(fim => fim < f.inicio)
      if (c === -1) c = fimDaColuna.length
      fimDaColuna[c] = f.fim
      f.coluna = c + 1
    })

  const fluxosPorLinha: Fluxo[][] = itens.map(() => [])
  fluxos.forEach(f => {
    for (let l = f.inicio; l <= f.fim; l++) fluxosPorLinha[l].push(f)
  })

  return { fluxos, fluxosPorLinha, totalColunas: fimDaColuna.length + 1 }
}

export const rotuloAvaliacao = (fluxo: Fluxo): string =>
  fluxo.dataAvaliacao
    ? `Avaliação de ${formatarData(fluxo.dataAvaliacao)}`
    : 'Avaliação vinculada'

export const rotuloTratamentos = (total: number): string =>
  total === 0
    ? 'Sem tratamentos vinculados'
    : total === 1
      ? '1 tratamento vinculado'
      : `${total} tratamentos vinculados`
