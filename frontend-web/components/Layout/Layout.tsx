'use client'

import { ReactNode, useEffect, useState } from 'react'
import { Menu } from 'lucide-react'
import BarraLateral from './BarraLateral'
import './Layout.css'

interface PropsLayout {
  children: ReactNode
  perfil: 'ROLE_ADMIN' | 'ROLE_PROFISSIONAL'
}

const Layout = ({ children, perfil }: PropsLayout) => {
  const [barraLateralAberta, setBarraLateralAberta] = useState(true)

  useEffect(() => {
    if (window.innerWidth <= 768) {
      setBarraLateralAberta(false)
    }
  }, [])

  const alternarBarraLateral = () => setBarraLateralAberta(prev => !prev)
  const fecharBarraLateral = () => setBarraLateralAberta(false)

  // Esc fecha o menu no mobile, como o toque fora dele. No desktop a barra
  // aberta é o estado normal e o Esc não mexe nela.
  useEffect(() => {
    if (!barraLateralAberta) return
    const aoTeclar = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && window.innerWidth <= 768) {
        setBarraLateralAberta(false)
      }
    }
    window.addEventListener('keydown', aoTeclar)
    return () => window.removeEventListener('keydown', aoTeclar)
  }, [barraLateralAberta])

  return (
    <div className="layout">
      {/* Barra superior só no mobile. Fica no fluxo, acima do <main>, e não
          flutuando: assim não cobre o título das páginas e os cabeçalhos
          sticky (top: 0) do conteúdo grudam logo abaixo dela. */}
      <header className="mobile-topbar">
        <button
          className="mobile-topbar-toggle"
          onClick={alternarBarraLateral}
          aria-label="Abrir menu"
          aria-expanded={barraLateralAberta}
        >
          <Menu size={22} />
        </button>
        <span className="mobile-topbar-brand">ProntoDigital</span>
      </header>
      <BarraLateral
        aberta={barraLateralAberta}
        alternar={alternarBarraLateral}
        fechar={fecharBarraLateral}
        perfil={perfil}
      />
      {/* Fundo escurecido atrás do menu aberto: tocar nele fecha o menu.
          Só aparece no mobile (o CSS o esconde acima de 768px). */}
      {barraLateralAberta && (
        <div
          className="sidebar-backdrop"
          onClick={fecharBarraLateral}
          aria-hidden="true"
        />
      )}
      <main
        className={`main-content ${barraLateralAberta ? 'sidebar-open' : 'sidebar-closed'}`}
      >
        {children}
      </main>
    </div>
  )
}

export default Layout
