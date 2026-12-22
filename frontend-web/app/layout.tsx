import type { Metadata, Viewport } from 'next'
import { Inter } from 'next/font/google'
import { AuthProvider } from '../contexts/AuthContext'
import { ProtetorDeRota } from '../components/ProtetorDeRota'
import './globals.css'
import ConteinerNotificacoes from '@/components/Toast/ToastContainer'
import { ProvedorNotificacao } from '@/contexts/ToastContext'
import AjusteTecladoVirtual from '@/components/AjusteTecladoVirtual'

const inter = Inter({ subsets: ['latin'] })

export const metadata: Metadata = {
  title: 'ProntuDigital',
  description: 'Prontuário eletrônico e agendamento da clínica',
  // O <link rel="manifest"> sai sozinho de app/manifest.ts.
  // No iPhone, o Safari ignora parte do manifesto: estas tags fazem o app
  // adicionado à Tela de Início abrir sem a barra do navegador.
  appleWebApp: {
    capable: true,
    title: 'ProntuDigital',
    statusBarStyle: 'default',
  },
  icons: {
    apple: [{ url: '/icone-app/180', sizes: '180x180', type: 'image/png' }],
  },
}

export const viewport: Viewport = {
  themeColor: '#2b6cb0',
  width: 'device-width',
  initialScale: 1,
  // Teclado virtual como em app nativo: a página ENCOLHE para caber acima
  // dele, em vez de o teclado se sobrepor a ela. Sem isto (padrão do Chrome
  // Android, "resizes-visual"), elementos position: fixed — modais, barra
  // lateral — mantêm a altura cheia e a parte de baixo fica atrás do teclado.
  // Com "resizes-content", 100dvh, inset: 0 etc. passam a medir só a área
  // acima do teclado. O Safari do iOS ignora a opção (lá o teclado sempre
  // empurra a página).
  interactiveWidget: 'resizes-content',
}

export default function RootLayout({
  children,
}: {
  children: React.ReactNode
}) {
  return (
    <html lang="pt-BR">
      <body className={inter.className} suppressHydrationWarning>
        <AuthProvider>
          <ProvedorNotificacao>
            <ProtetorDeRota>{children}</ProtetorDeRota>
            <ConteinerNotificacoes />
            <AjusteTecladoVirtual />
          </ProvedorNotificacao>
        </AuthProvider>
      </body>
    </html>
  )
}
