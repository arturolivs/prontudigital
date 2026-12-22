import type { MetadataRoute } from 'next'

/**
 * Manifesto do app instalável (PWA), servido em /manifest.webmanifest.
 *
 * `display: 'standalone'` é o que tira a barra do navegador: instalado pela
 * tela inicial ("Instalar app" / "Adicionar à tela inicial"), o sistema abre
 * em janela própria, como um app nativo. Acessado por uma aba comum, a barra
 * do navegador continua lá — nenhuma página consegue escondê-la.
 */
export default function manifest(): MetadataRoute.Manifest {
  return {
    name: 'ProntuDigital',
    short_name: 'ProntuDigital',
    description: 'Prontuário eletrônico e agendamento da clínica',
    // A raiz redireciona para /dashboard e o AuthContext leva cada perfil
    // (ou quem não está logado) para a tela certa.
    start_url: '/',
    scope: '/',
    display: 'standalone',
    orientation: 'portrait',
    background_color: '#eef2f7', // --color-bg-page: fundo da tela de abertura
    theme_color: '#2b6cb0', // --color-brand: cor da barra de status do celular
    lang: 'pt-BR',
    icons: [
      {
        src: '/icone-app/192',
        sizes: '192x192',
        type: 'image/png',
        purpose: 'any',
      },
      {
        src: '/icone-app/512',
        sizes: '512x512',
        type: 'image/png',
        purpose: 'any',
      },
      // Maskable: o Android recorta no formato do launcher (círculo, gota...).
      // O desenho cabe na zona segura central, então o mesmo PNG serve.
      {
        src: '/icone-app/512',
        sizes: '512x512',
        type: 'image/png',
        purpose: 'maskable',
      },
    ],
  }
}
