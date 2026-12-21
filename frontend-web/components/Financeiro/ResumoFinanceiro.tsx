'use client'

import { formatarMoeda } from '@/lib/mascaras'
import {
  ROTULO_FORMA_PAGAMENTO,
  ResumoFinanceiro as Resumo,
  TotaisFinanceiros,
} from '@/tipos/financeiro'
import './Financeiro.css'

interface Props {
  resumo: Resumo
}

function Celulas({ totais }: { totais: TotaisFinanceiros }) {
  return (
    <>
      <td className="fin-col-valor fin-valor--entrada">
        {formatarMoeda(totais.entradas)}
      </td>
      <td className="fin-col-valor fin-valor--saida">
        {formatarMoeda(totais.saidas)}
      </td>
      <td
        className={`fin-col-valor fin-col-saldo${totais.saldo < 0 ? ' fin-valor--saida' : ''}`}
      >
        {formatarMoeda(totais.saldo)}
      </td>
    </>
  )
}

function Cabecalho({ primeira }: { primeira: string }) {
  return (
    <thead>
      <tr>
        <th>{primeira}</th>
        <th className="fin-col-valor">Entradas</th>
        <th className="fin-col-valor">Saídas</th>
        <th className="fin-col-valor">Saldo</th>
      </tr>
    </thead>
  )
}

/** RF26 — totais por forma de pagamento e por vínculo no recorte. */
export default function ResumoFinanceiro({ resumo }: Props) {
  return (
    <div className="fin-resumo">
      <section className="fin-painel">
        <h2 className="fin-painel-titulo">Por forma de pagamento</h2>
        <div className="fin-tabela-scroll">
          <table className="fin-tabela">
            <Cabecalho primeira="Forma" />
            <tbody>
              {resumo.porFormaPagamento.map(linha => (
                <tr key={linha.formaPagamento}>
                  <td>{ROTULO_FORMA_PAGAMENTO[linha.formaPagamento]}</td>
                  <Celulas totais={linha.totais} />
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      <section className="fin-painel">
        <h2 className="fin-painel-titulo">Por vínculo</h2>
        <div className="fin-tabela-scroll">
          <table className="fin-tabela">
            <Cabecalho primeira="Vínculo" />
            <tbody>
              {resumo.porVinculo.map(linha => (
                <tr
                  key={linha.profissionalUuid ?? 'clinica'}
                  className={linha.clinica ? 'fin-linha-clinica' : undefined}
                >
                  <td>{linha.nome}</td>
                  <Celulas totais={linha.totais} />
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  )
}
