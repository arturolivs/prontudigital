'use client'

import './PaginacaoTabela.css'

/** Valor da opção "Todos" no seletor de itens por página. */
export const TODOS = 0

/**
 * Página pedida quando a opção é "Todos": o limite padrão do Spring
 * (spring.data.web.pageable.max-page-size). Endpoints com limite menor, como
 * o financeiro (100), devolvem páginas menores e a paginação continua valendo.
 */
export const TAMANHO_TODOS = 2000

/** Quantidades oferecidas no seletor. */
export const OPCOES_ITENS_POR_PAGINA = [5, 10, 20, 50, TODOS] as const
export const ITENS_POR_PAGINA_PADRAO = 10

/** Tamanho de página a usar na consulta ou no recorte da lista. */
export function tamanhoDaPagina(itensPorPagina: number): number {
  return itensPorPagina === TODOS ? TAMANHO_TODOS : itensPorPagina
}

interface Props {
  /** Página atual, a partir de 1. */
  pagina: number
  totalPaginas: number
  totalItens: number
  /** Opção do seletor; TODOS para todos. */
  itensPorPagina: number
  /**
   * Tamanho real da página, quando a fonte pode devolver menos que o pedido
   * (o backend limita). Por padrão, tamanhoDaPagina(itensPorPagina).
   */
  tamanhoPagina?: number
  onMudar: (pagina: number) => void
  /** Troca a quantidade por página; a tela deve voltar para a página 1. */
  onMudarItensPorPagina: (quantidade: number) => void
  /** Rótulo dos itens no contador, no plural: "usuários", "procedimentos". */
  rotuloItens: string
  desabilitada?: boolean
}

/** Números visíveis: primeira, última e vizinhas da atual, com reticências. */
function gerarPaginas(total: number, atual: number): (number | '...')[] {
  if (total <= 7) return Array.from({ length: total }, (_, i) => i + 1)
  const paginas: (number | '...')[] = [1]
  if (atual > 3) paginas.push('...')
  for (let i = Math.max(2, atual - 1); i <= Math.min(total - 1, atual + 1); i++)
    paginas.push(i)
  if (atual < total - 2) paginas.push('...')
  paginas.push(total)
  return paginas
}

/**
 * Rodapé de tabela paginada: contador "1–10 de 37", seletor de itens por
 * página e os botões de página, sempre visíveis; com uma página só, Anterior
 * e Próximo ficam desabilitados.
 */
export default function PaginacaoTabela({
  pagina,
  totalPaginas,
  totalItens,
  itensPorPagina,
  tamanhoPagina,
  onMudar,
  onMudarItensPorPagina,
  rotuloItens,
  desabilitada = false,
}: Props) {
  const tamanho = tamanhoPagina || tamanhoDaPagina(itensPorPagina)
  const inicio = totalItens === 0 ? 0 : (pagina - 1) * tamanho + 1
  const fim = Math.min(pagina * tamanho, totalItens)

  return (
    <div className="tab-pag">
      <div className="tab-pag-resumo">
        <span className="tab-pag-info">
          {inicio}–{fim} de {totalItens} {rotuloItens}
        </span>
        <label className="tab-pag-tamanho">
          Itens por página
          <select
            value={itensPorPagina}
            onChange={e => onMudarItensPorPagina(Number(e.target.value))}
            disabled={desabilitada}
          >
            {OPCOES_ITENS_POR_PAGINA.map(n => (
              <option key={n} value={n}>
                {n === TODOS ? 'Todos' : n}
              </option>
            ))}
          </select>
        </label>
      </div>

      <nav
        className="tab-pag-controles"
        aria-label={`Paginação de ${rotuloItens}`}
      >
        <button
          className="tab-pag-btn"
          onClick={() => onMudar(pagina - 1)}
          disabled={desabilitada || pagina === 1}
        >
          ← Anterior
        </button>
        {gerarPaginas(totalPaginas, pagina).map((p, i) =>
          p === '...' ? (
            <span key={`ellipsis-${i}`} className="tab-pag-reticencias">
              …
            </span>
          ) : (
            <button
              key={p}
              className={`tab-pag-btn${pagina === p ? ' tab-pag-ativa' : ''}`}
              onClick={() => onMudar(p)}
              disabled={desabilitada}
              aria-current={pagina === p ? 'page' : undefined}
            >
              {p}
            </button>
          ),
        )}
        <button
          className="tab-pag-btn"
          onClick={() => onMudar(pagina + 1)}
          disabled={desabilitada || pagina === totalPaginas}
        >
          Próximo →
        </button>
      </nav>
    </div>
  )
}
