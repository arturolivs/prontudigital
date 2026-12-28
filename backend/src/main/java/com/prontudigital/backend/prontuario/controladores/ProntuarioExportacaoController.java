package com.prontudigital.backend.prontuario.controladores;

import com.prontudigital.backend.compartilhado.documento.ArquivoGerado;
import com.prontudigital.backend.prontuario.servicos.ProntuarioExportacaoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/prontuario/pacientes/{pacienteUuid}")
@RequiredArgsConstructor
@Tag(name = "Prontuario - Exportacao",
        description = "Prontuario completo do paciente em PDF")
@SecurityRequirement(name = "bearerAuth")
public class ProntuarioExportacaoController {

    private final ProntuarioExportacaoService exportacaoService;

    @GetMapping("/pdf")
    @Operation(summary = "Exportar o prontuario em PDF",
            description = "Cadastro, anamnese, todos os atendimentos com as fichas de evolucao, "
                    + "prescricoes, atestados e a lista de anexos. Mesma regra de acesso do "
                    + "historico: ADMIN qualquer paciente; PROFISSIONAL apenas pacientes com quem "
                    + "possui agendamento; PACIENTE apenas o proprio.")
    @ApiResponse(responseCode = "200", description = "PDF do prontuario")
    @ApiResponse(responseCode = "403", description = "Sem acesso ao prontuario do paciente")
    public ResponseEntity<byte[]> exportarPdf(@PathVariable UUID pacienteUuid) {
        ArquivoGerado arquivo = exportacaoService.gerarPdf(pacienteUuid);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(arquivo.nomeArquivo())
                                .build()
                                .toString())
                .contentType(MediaType.parseMediaType(arquivo.contentType()))
                .body(arquivo.conteudo());
    }
}
