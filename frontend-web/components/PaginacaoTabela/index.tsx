'use client'

import './PaginacaoTabela.css'

interface Props {
  /** Página atual, a partir de 1. */
  pagina: number
  totalPaginas: number
  totalItens: number
  itensPorPagina: number
  onMudar: (pagina: number) => void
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
 * Rodapé de tabela paginada: contador "1–10 de 37" sempre visível e os
 * controles de página quando há mais de uma.
 */
export default function PaginacaoTabela({
  pagina,
  totalPaginas,
  totalItens,
  itensPorPagina,
  onMudar,
  rotuloItens,
  desabilitada = false,
}: Props) {
  if (totalItens === 0) return null

  const inicio = (pagina - 1) * itensPorPagina + 1
  const fim = Math.min(pagina * itensPorPagina, totalItens)

  return (
    <div className="tab-pag">
      <span className="tab-pag-info">
        {inicio}–{fim} de {totalItens} {rotuloItens}
      </span>

      {totalPaginas > 1 && (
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
      )}
    </div>
  )
}
