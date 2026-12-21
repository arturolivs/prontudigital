'use client'

import { Pencil, Trash2 } from 'lucide-react'
import { formatarDataISO } from '@/lib/financeiro-ui'
import { formatarMoeda } from '@/lib/mascaras'
import {
  LancamentoFinanceiro,
  ROTULO_CATEGORIA,
  ROTULO_FORMA_PAGAMENTO,
} from '@/tipos/financeiro'
import './Financeiro.css'

interface Props {
  lancamentos: LancamentoFinanceiro[]
  /** Coluna de vínculo: útil ao ADMIN; o profissional só vê os próprios. */
  mostrarVinculo?: boolean
  /** Sem os dois callbacks a tabela é somente leitura (RF27). */
  onEditar?: (lancamento: LancamentoFinanceiro) => void
  onExcluir?: (lancamento: LancamentoFinanceiro) => void
}

/** Quem criou e quem alterou por último (RF24), para o title da linha. */
const auditoria = (l: LancamentoFinanceiro) => {
  const partes = [`Registrado por ${l.nomeCriadoPor ?? '—'}`]
  if (l.atualizadoEm) {
    partes.push(
      `alterado por ${l.nomeAtualizadoPor ?? '—'} em ${new Date(
        l.atualizadoEm,
      ).toLocaleString('pt-BR')}`,
    )
  }
  return partes.join(' · ')
}

export default function TabelaLancamentos({
  lancamentos,
  mostrarVinculo = false,
  onEditar,
  onExcluir,
}: Props) {
  const comAcoes = Boolean(onEditar || onExcluir)

  if (lancamentos.length === 0) {
    return (
      <p className="fin-vazio">
        Nenhum lançamento no período com os filtros escolhidos.
      </p>
    )
  }

  return (
    <div className="fin-tabela-scroll">
      <table className="fin-tabela">
        <thead>
          <tr>
            <th>Data</th>
            <th>Descrição</th>
            <th>Categoria</th>
            <th>Forma</th>
            {mostrarVinculo && <th>Vínculo</th>}
            <th className="fin-col-valor">Valor</th>
            {comAcoes && <th className="fin-col-acoes">Ações</th>}
          </tr>
        </thead>
        <tbody>
          {lancamentos.map(l => {
            const entrada = l.tipo === 'ENTRADA'
            return (
              <tr key={l.uuid} title={auditoria(l)}>
                <td>{formatarDataISO(l.dataLancamento)}</td>
                <td className="fin-col-descricao">{l.descricao}</td>
                <td>{ROTULO_CATEGORIA[l.categoria]}</td>
                <td>{ROTULO_FORMA_PAGAMENTO[l.formaPagamento]}</td>
                {mostrarVinculo && (
                  <td>
                    {l.profissionalUuid ? (
                      l.nomeProfissional
                    ) : (
                      <span className="fin-tag-clinica">Clínica (geral)</span>
                    )}
                  </td>
                )}
                <td
                  className={`fin-col-valor ${entrada ? 'fin-valor--entrada' : 'fin-valor--saida'}`}
                >
                  {entrada ? '+ ' : '− '}
                  {formatarMoeda(l.valor)}
                </td>
                {comAcoes && (
                  <td className="fin-col-acoes">
                    {onEditar && (
                      <button
                        className="fin-btn-icone"
                        onClick={() => onEditar(l)}
                        title="Editar"
                        aria-label={`Editar lançamento ${l.descricao}`}
                      >
                        <Pencil size={14} />
                      </button>
                    )}
                    {onExcluir && (
                      <button
                        className="fin-btn-icone fin-btn-icone--perigo"
                        onClick={() => onExcluir(l)}
                        title="Excluir"
                        aria-label={`Excluir lançamento ${l.descricao}`}
                      >
                        <Trash2 size={14} />
                      </button>
                    )}
                  </td>
                )}
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}
