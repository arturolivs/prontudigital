'use client'

import './Financeiro.css'

interface Props {
  /** Página atual, a partir de 0 (como no backend). */
  pagina: number
  totalPaginas: number
  totalItens: number
  onMudar: (pagina: number) => void
  desabilitada?: boolean
}

export default function Paginacao({
  pagina,
  totalPaginas,
  totalItens,
  onMudar,
  desabilitada = false,
}: Props) {
  if (totalPaginas <= 1) return null

  return (
    <nav className="fin-paginacao" aria-label="Paginação dos lançamentos">
      <button
        className="fin-btn-secundario"
        onClick={() => onMudar(pagina - 1)}
        disabled={desabilitada || pagina === 0}
      >
        ← Anterior
      </button>
      <span className="fin-paginacao-info">
        Página {pagina + 1} de {totalPaginas} · {totalItens} lançamentos
      </span>
      <button
        className="fin-btn-secundario"
        onClick={() => onMudar(pagina + 1)}
        disabled={desabilitada || pagina >= totalPaginas - 1}
      >
        Próxima →
      </button>
    </nav>
  )
}
