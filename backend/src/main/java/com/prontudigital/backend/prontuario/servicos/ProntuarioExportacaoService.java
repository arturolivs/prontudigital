package com.prontudigital.backend.prontuario.servicos;

import com.prontudigital.backend.compartilhado.documento.ArquivoGerado;

import java.util.UUID;

/** Exportacao do prontuario completo do paciente. */
public interface ProntuarioExportacaoService {

    /**
     * PDF com cadastro, anamnese, todos os atendimentos com as fichas de
     * evolucao, prescricoes, atestados e anexos. Mesma regra de acesso do
     * historico clinico.
     */
    ArquivoGerado gerarPdf(UUID pacienteUuid);
}
