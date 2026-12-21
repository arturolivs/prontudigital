'use client'

import { ArrowDownLeft, ArrowUpRight, Scale } from 'lucide-react'
import { formatarMoeda } from '@/lib/mascaras'
import { TotaisFinanceiros } from '@/tipos/financeiro'
import './Financeiro.css'

interface Props {
  totais: TotaisFinanceiros | null
  carregando?: boolean
}

/** Entradas, saídas e saldo do filtro inteiro (RF25/RF27). */
export default function CartoesTotais({ totais, carregando = false }: Props) {
  const valor = (n?: number) =>
    totais && n !== undefined && !carregando ? formatarMoeda(n) : '—'

  const saldoNegativo = (totais?.saldo ?? 0) < 0

  return (
    <div className="fin-cartoes" aria-busy={carregando}>
      <div className="fin-cartao fin-cartao--entrada">
        <div className="fin-cartao-icone">
          <ArrowDownLeft size={18} strokeWidth={2} />
        </div>
        <div>
          <span className="fin-cartao-rotulo">Entradas</span>
          <span className="fin-cartao-valor">{valor(totais?.entradas)}</span>
        </div>
      </div>

      <div className="fin-cartao fin-cartao--saida">
        <div className="fin-cartao-icone">
          <ArrowUpRight size={18} strokeWidth={2} />
        </div>
        <div>
          <span className="fin-cartao-rotulo">Saídas</span>
          <span className="fin-cartao-valor">{valor(totais?.saidas)}</span>
        </div>
      </div>

      <div
        className={`fin-cartao fin-cartao--saldo${saldoNegativo ? ' fin-cartao--negativo' : ''}`}
      >
        <div className="fin-cartao-icone">
          <Scale size={18} strokeWidth={2} />
        </div>
        <div>
          <span className="fin-cartao-rotulo">Saldo</span>
          <span className="fin-cartao-valor">{valor(totais?.saldo)}</span>
        </div>
      </div>
    </div>
  )
}
