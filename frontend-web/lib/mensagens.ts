/**
 * Fonte única das mensagens de feedback do frontend.
 *
 * Regra de ownership:
 * - ERROS de chamadas à API vêm do backend (messages.properties). Use
 *   `mensagemErro(err, fallback)` para exibir a mensagem do backend e recorrer
 *   a um texto local apenas quando o backend estiver inacessível (erro de rede).
 * - SUCESSOS e VALIDAÇÕES client-side ficam centralizados aqui (o backend não
 *   os expõe hoje), evitando literais espalhados pelas páginas.
 */
export const MENSAGENS = {
  erro: {
    generico: 'Ocorreu um erro. Tente novamente.',
    carregarAgendamentos: 'Erro ao carregar agendamentos',
    criarAgendamento: 'Erro ao criar agendamento.',
    confirmarAgendamento: 'Não foi possível confirmar o agendamento.',
    criarCadastro: 'Erro ao criar cadastro. Verifique os dados.',
    carregarProfissionais: 'Não foi possível carregar os profissionais.',
    carregarAgendamento: 'Não foi possível carregar o agendamento.',
    carregarPacientes: 'Erro ao carregar pacientes',
    carregarUsuarios: 'Erro ao carregar lista de usuários',
    carregarPerfil: 'Erro ao carregar dados do perfil',
    salvarPerfil: 'Erro ao salvar perfil',
    enviarAvatar: 'Erro ao enviar a foto de perfil.',
    removerAvatar: 'Erro ao remover a foto de perfil.',
    avatarTipoInvalido:
      'Formato não suportado. Envie uma imagem JPG, PNG ou WEBP.',
    avatarTamanho: 'Imagem muito grande. O tamanho máximo é 2 MB.',
    alterarSenha: 'Erro ao alterar senha',
    salvarUsuario: 'Erro ao salvar usuário',
    excluirUsuario: 'Erro ao excluir usuário',
    alterarStatusUsuario: 'Erro ao alterar status do usuário',
    login: 'Erro ao fazer login',
    credenciaisInvalidas: 'Usuário ou senha inválidos.',
    finalizarConsulta: 'Erro ao finalizar consulta.',
    registrarHorario: 'Erro ao registrar o horário.',
    criarRegraRecorrente: 'Erro ao criar regra recorrente.',
    removerRegra: 'Erro ao remover a regra.',
    removerBloqueio: 'Erro ao remover o bloqueio.',
    identificarProfissional: 'Não foi possível identificar o profissional.',
    carregarHorariosIndisponiveis: 'Erro ao carregar horários indisponíveis.',
    carregarHorariosTrabalho: 'Erro ao carregar os horários de trabalho.',
    gerarRelatorio: 'Erro ao gerar o relatório.',
    exportarRelatorio: 'Erro ao exportar o relatório.',
    carregarAtestados: 'Erro ao carregar os atestados.',
    emitirAtestado: 'Erro ao emitir o atestado.',
    baixarAtestado: 'Não foi possível abrir o atestado.',
    excluirAtestado: 'Erro ao remover o atestado.',
    criarHorarioTrabalho: 'Erro ao cadastrar o horário de trabalho.',
    removerHorarioTrabalho: 'Erro ao remover o horário de trabalho.',
    carregarPrescricoes: 'Erro ao carregar as prescrições.',
    salvarPrescricao: 'Erro ao salvar a prescrição.',
    excluirPrescricao: 'Erro ao excluir a prescrição.',
    carregarAnexos: 'Erro ao carregar os anexos.',
    enviarAnexo: 'Erro ao enviar o anexo.',
    excluirAnexo: 'Erro ao excluir o anexo.',
    abrirAnexo: 'Não foi possível abrir o anexo.',
    anexoTipoInvalido:
      'Tipo de arquivo não permitido. Envie imagem (JPG, PNG, WEBP) ou PDF.',
    anexoTamanho: 'Arquivo muito grande. O tamanho máximo é 10 MB.',
    carregarHistorico: 'Erro ao carregar o histórico clínico.',
    carregarAnamnese: 'Erro ao carregar a anamnese do paciente.',
    carregarProcedimentos: 'Erro ao carregar os procedimentos.',
    salvarProcedimento: 'Erro ao salvar o procedimento.',
    excluirProcedimento: 'Erro ao excluir o procedimento.',
    salvarCadastroPaciente: 'Erro ao salvar o cadastro do paciente.',
    carregarConfiguracao: 'Erro ao carregar a configuração da clínica.',
    salvarConfiguracao: 'Erro ao salvar a configuração da clínica.',
    enviarLogo: 'Erro ao enviar a logo.',
    removerLogo: 'Erro ao remover a logo.',
    logoTipoInvalido:
      'Formato não permitido para a logo. Envie JPG, PNG ou WEBP.',
    logoTamanho: 'Logo muito grande. O tamanho máximo é 2 MB.',
    carregarFinanceiro: 'Erro ao carregar os lançamentos financeiros.',
    carregarResumoFinanceiro: 'Erro ao carregar o resumo financeiro.',
    salvarLancamento: 'Erro ao salvar o lançamento.',
    excluirLancamento: 'Erro ao excluir o lançamento.',
    exportarFinanceiro: 'Erro ao exportar os lançamentos.',
  },
  sucesso: {
    horarioRegistrado: 'Horário registrado com sucesso!',
    regraCriada: 'Regra recorrente criada com sucesso!',
    bloqueioRemovido: 'Bloqueio removido com sucesso!',
    regraRemovida: 'Regra recorrente removida!',
    horarioTrabalhoCriado: 'Horário de trabalho cadastrado!',
    horarioTrabalhoRemovido: 'Horário de trabalho removido!',
    atestadoEmitido: 'Atestado emitido com sucesso!',
    atestadoRemovido: 'Atestado removido.',
    regrasCriadas: (n: number) => `${n} regras recorrentes criadas!`,
    usuarioExcluido: 'Usuário excluído com sucesso!',
    usuarioAtualizado: 'Usuário atualizado com sucesso!',
    usuarioCriado: 'Usuário criado com sucesso!',
    perfilAtualizado: 'Perfil atualizado com sucesso!',
    avatarAtualizado: 'Foto de perfil atualizada!',
    avatarRemovido: 'Foto de perfil removida.',
    senhaAlterada: 'Senha alterada com sucesso!',
    consultaFinalizada: 'Consulta finalizada com sucesso!',
    prescricaoCriada: 'Prescrição registrada com sucesso!',
    prescricaoAtualizada: 'Prescrição atualizada com sucesso!',
    prescricaoExcluida: 'Prescrição excluída com sucesso!',
    anexoEnviado: 'Anexo enviado com sucesso!',
    anexoExcluido: 'Anexo excluído com sucesso!',
    cadastroPacienteSalvo: 'Cadastro do paciente atualizado!',
    configuracaoSalva: 'Configurações da clínica salvas!',
    logoEnviada: 'Logo atualizada!',
    logoRemovida: 'Logo removida.',
    procedimentoCriado: 'Procedimento criado com sucesso!',
    procedimentoAtualizado: 'Procedimento atualizado com sucesso!',
    procedimentoExcluido: 'Procedimento excluído com sucesso!',
    lancamentoCriado: 'Lançamento registrado com sucesso!',
    lancamentoAtualizado: 'Lançamento atualizado com sucesso!',
    lancamentoExcluido: 'Lançamento excluído.',
  },
  validacao: {
    // Mensagens genéricas do CampoValidado (validação nativa: required,
    // type, minLength, min/max…). Substituem os balões do navegador.
    campoObrigatorio: 'Campo obrigatório',
    emailFormato: 'Informe um email válido, ex.: nome@exemplo.com',
    formatoInvalido: 'Valor em formato inválido',
    valorMinimo: 'Valor abaixo do mínimo permitido',
    valorMaximo: 'Valor acima do máximo permitido',
    nomeObrigatorio: 'Nome é obrigatório',
    descricaoPrescricaoObrigatoria:
      'Informe o medicamento ou cuidado prescrito',
    emailInvalido: 'Email inválido',
    senhaAtualObrigatoria: 'Informe a senha atual',
    novaSenhaObrigatoria: 'Informe a nova senha',
    senhaMinima: 'A senha deve ter pelo menos 6 caracteres',
    confirmarSenhaObrigatoria: 'Confirme a nova senha',
    senhasNaoCoincidem: 'As senhas não coincidem',
    horarioTerminoInvalido:
      'O horário de término deve ser posterior ao de início.',
    selecioneDiaSemana: 'Selecione ao menos um dia da semana.',
    periodoInvertido: 'A data final deve ser igual ou posterior à inicial.',
    diasAfastamentoObrigatorio:
      'Informe a quantidade de dias para o atestado de afastamento.',
    diasJaComRegra:
      'Todos os dias selecionados já possuem regras recorrentes. Selecione um novo dia para adicionar.',
    dorForaDaEscala: 'A escala de dor deve ser um número inteiro de 0 a 10.',
    medidaForaDaFaixa:
      'As medidas da ferida devem ser números entre 0 e 999,99 cm.',
    valorMonetarioPositivo: 'Informe um valor maior que zero.',
  },
} as const

/**
 * Extrai a mensagem de erro priorizando o que o backend retornou, depois
 * `err.message`, e por fim um fallback local.
 *
 * O corpo de erro é o `ErroRespostaDTO` do backend, cujos campos são em
 * PORTUGUÊS (`mensagem`, `detalhes`) — não `message`. O `detalhes` só vem
 * preenchido em falha de validação (422), com um item por campo recusado
 * (`"dorEscala: deve ser menor que ou igual à 10"`); sem ele o usuário recebe
 * só "Verifique os campos enviados", que não diz o que corrigir.
 */
export function mensagemErro(
  err: unknown,
  fallback: string = MENSAGENS.erro.generico,
): string {
  const e = err as {
    response?: { data?: { mensagem?: string; detalhes?: string[] } }
    message?: string
  }

  const dados = e?.response?.data
  const base = dados?.mensagem || e?.message || fallback

  return dados?.detalhes?.length ? `${base} ${dados.detalhes.join('; ')}` : base
}
