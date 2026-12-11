'use client'

import { useState } from 'react'
import { FileText, Sheet } from 'lucide-react'
import { useNotificacao } from '@/contexts/ToastContext'
import { erroDeDownload } from '@/lib/download'
import { MENSAGENS, mensagemErro } from '@/lib/mensagens'
import { FormatoExportacao } from '@/tipos/relatorio'
import './Financeiro.css'

interface Props {
  /** Baixa o arquivo do recorte aplicado na tela. */
  onExportar: (formato: FormatoExportacao) => Promise<void>
  desabilitado?: boolean
}

/** RF28 — exportar o recorte atual em PDF ou Excel. */
export default function BotoesExportacao({
  onExportar,
  desabilitado = false,
}: Props) {
  const { exibirNotificacao } = useNotificacao()
  const [exportando, setExportando] = useState<FormatoExportacao | null>(null)

  const exportar = async (formato: FormatoExportacao) => {
    setExportando(formato)
    try {
      await onExportar(formato)
    } catch (err) {
      exibirNotificacao(
        mensagemErro(
          await erroDeDownload(err),
          MENSAGENS.erro.exportarFinanceiro,
        ),
        'error',
        6000,
      )
    } finally {
      setExportando(null)
    }
  }

  const bloqueado = desabilitado || exportando !== null

  return (
    <div className="fin-exportacao">
      <button
        className="fin-btn-secundario fin-btn-pequeno"
        onClick={() => exportar('PDF')}
        disabled={bloqueado}
      >
        <FileText size={14} strokeWidth={1.75} />
        {exportando === 'PDF' ? 'Gerando…' : 'PDF'}
      </button>
      <button
        className="fin-btn-secundario fin-btn-pequeno"
        onClick={() => exportar('XLSX')}
        disabled={bloqueado}
      >
        <Sheet size={14} strokeWidth={1.75} />
        {exportando === 'XLSX' ? 'Gerando…' : 'Excel'}
      </button>
    </div>
  )
}
