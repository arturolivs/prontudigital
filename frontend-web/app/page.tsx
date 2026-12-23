'use client'

import { useEffect } from 'react'
import { useRouter } from 'next/navigation'
import { useAuth } from '../contexts/AuthContext'
import { PERFIS } from '../tipos/autenticacao'
import Loading from './loading'

/**
 * Tela inicial de cada perfil — as mesmas que o login usa (AuthContext).
 * A ordem é a prioridade: quem acumula perfis cai na tela do primeiro que
 * tiver, então o ADMIN vem antes.
 */
const TELA_INICIAL_POR_PERFIL: readonly [perfil: string, rota: string][] = [
  [PERFIS.ADMIN, '/dashboard'],
  [PERFIS.PROFISSIONAL, '/agenda'],
  [PERFIS.PACIENTE, '/minha-agenda'],
]

const ROTA_SEM_ACESSO = '/login'

function telaInicial(perfis: string[] | undefined): string {
  const encontrada = TELA_INICIAL_POR_PERFIL.find(([perfil]) =>
    perfis?.includes(perfil),
  )
  return encontrada?.[1] ?? ROTA_SEM_ACESSO
}

/**
 * Raiz do site e ponto de entrada do app instalado (start_url "/" em
 * app/manifest.ts): manda cada perfil para a sua tela inicial, e quem não
 * está logado (ou não tem perfil conhecido) para o login.
 */
export default function Home() {
  const { usuario, isLoading } = useAuth()
  const router = useRouter()

  useEffect(() => {
    if (isLoading) return
    router.replace(telaInicial(usuario?.perfis))
  }, [usuario, isLoading, router])

  return <Loading />
}
