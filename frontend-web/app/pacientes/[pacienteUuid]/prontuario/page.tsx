'use client'

import { useState } from 'react'
import Link from 'next/link'
import { useParams, useSearchParams } from 'next/navigation'
import { FileDown } from 'lucide-react'
import { RotaProtegida } from '../../../../components/RotaProtegida'
import { useAuth } from '../../../../contexts/AuthContext'
import { useNotificacao } from '@/contexts/ToastContext'
import { historicoAPI } from '@/lib/historico.service'
import { erroDeDownload } from '@/lib/download'
import { MENSAGENS, mensagemErro } from '@/lib/mensagens'
import Layout from '@/components/Layout/Layout'
import PainelPrescricoes from '@/components/PainelProntuario/PainelPrescricoes'
import PainelAnexos from '@/components/PainelProntuario/PainelAnexos'
import PainelAtestados from '@/components/PainelProntuario/PainelAtestados'
import AbaHistorico from './AbaHistorico'
import './prontuario.css'

type Aba = 'historico' | 'prescricoes' | 'anexos' | 'atestados'

const ABAS: { id: Aba; rotulo: string }[] = [
  { id: 'historico', rotulo: 'Histórico' },
  { id: 'prescricoes', rotulo: 'Prescrições' },
  { id: 'anexos', rotulo: 'Anexos' },
  { id: 'atestados', rotulo: 'Atestados' },
]

/**
 * Listas que levam ao prontuário. O `?de=` diz de qual delas o usuário veio,
 * para o breadcrumb devolvê-lo ao mesmo lugar — a rota é a mesma nos dois
 * casos, então sem isso quem entra por /prontuarios volta para /pacientes.
 */
const ORIGENS = {
  prontuarios: { href: '/prontuarios', rotulo: 'Prontuários' },
  pacientes: { href: '/pacientes', rotulo: 'Pacientes' },
} as const

export default function ProntuarioPage() {
  const params = useParams()
  const searchParams = useSearchParams()
  const pacienteUuid = String(params.pacienteUuid)
  const nomeQuery = searchParams.get('nome')

  // `pacientes` é o padrão: cobre links antigos e URLs salvas sem o parâmetro.
  // `hasOwn` em vez de indexar direto porque o valor vem da URL — `?de=constructor`
  // acharia algo na cadeia de protótipos e passaria um href indefinido ao Link.
  const de = searchParams.get('de')
  const origem =
    de && Object.hasOwn(ORIGENS, de)
      ? ORIGENS[de as keyof typeof ORIGENS]
      : ORIGENS.pacientes

  const { usuario, temPerfil } = useAuth()

  const [aba, setAba] = useState<Aba>('historico')
  const [nomePaciente, setNomePaciente] = useState<string>(
    nomeQuery || 'Paciente',
  )
  const [exportando, setExportando] = useState(false)
  const { exibirNotificacao } = useNotificacao()

  const exportarPdf = async () => {
    setExportando(true)
    try {
      await historicoAPI.exportarPdf(pacienteUuid)
    } catch (err) {
      exibirNotificacao(
        mensagemErro(
          await erroDeDownload(err),
          MENSAGENS.erro.exportarProntuario,
        ),
        'error',
        5000,
      )
    } finally {
      setExportando(false)
    }
  }

  const isAdmin = temPerfil('ROLE_ADMIN')
  const isProfissional = temPerfil('ROLE_PROFISSIONAL')
  const hasRequiredRole = isAdmin || isProfissional

  if (!usuario || !hasRequiredRole) {
    return (
      <div className="min-h-screen flex items-center justify-center">
        <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-blue-600" />
      </div>
    )
  }

  return (
    <Layout perfil={isAdmin ? 'ROLE_ADMIN' : 'ROLE_PROFISSIONAL'}>
      <RotaProtegida perfisNecessarios={['ROLE_PROFISSIONAL', 'ROLE_ADMIN']}>
        <div className="pront-page">
          <div className="pront-breadcrumb">
            <Link href={origem.href} className="pront-voltar">
              ← {origem.rotulo}
            </Link>
          </div>

          <div className="pront-header">
            <div>
              <h1 className="pront-titulo">{nomePaciente}</h1>
              <span className="pront-subtitulo">Prontuário</span>
            </div>
            <button
              type="button"
              className="pront-btn-exportar"
              onClick={exportarPdf}
              disabled={exportando}
            >
              <FileDown size={16} aria-hidden="true" />
              {exportando ? 'Gerando PDF…' : 'Exportar PDF'}
            </button>
          </div>

          <div
            className="pront-tabs"
            role="tablist"
            aria-label="Seções do prontuário"
          >
            {ABAS.map(({ id, rotulo }) => (
              <button
                key={id}
                role="tab"
                aria-selected={aba === id}
                className={`pront-tab${aba === id ? ' pront-tab-ativa' : ''}`}
                onClick={() => setAba(id)}
              >
                {rotulo}
              </button>
            ))}
          </div>

          {aba === 'historico' && <AbaHistorico pacienteUuid={pacienteUuid} />}
          {aba === 'prescricoes' && (
            <PainelPrescricoes
              pacienteUuid={pacienteUuid}
              onNomePaciente={setNomePaciente}
            />
          )}
          {aba === 'anexos' && (
            <PainelAnexos
              pacienteUuid={pacienteUuid}
              onNomePaciente={setNomePaciente}
            />
          )}
          {aba === 'atestados' && (
            <PainelAtestados
              pacienteUuid={pacienteUuid}
              onNomePaciente={setNomePaciente}
            />
          )}
        </div>
      </RotaProtegida>
    </Layout>
  )
}
