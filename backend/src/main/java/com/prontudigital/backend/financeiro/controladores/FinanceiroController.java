package com.prontudigital.backend.financeiro.controladores;

import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroRequestDTO;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroResponseDTO;
import com.prontudigital.backend.financeiro.servicos.LancamentoFinanceiroService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Modulo financeiro (RF23-RF28).
 *
 * <p>A autorizacao e por metodo, e nao na classe, porque o profissional tambem
 * usa este controller para consultar os proprios lancamentos (RF27). Nenhuma
 * rota aceita PACIENTE (RN09).
 */
@RestController
@RequestMapping("/api/financeiro")
@RequiredArgsConstructor
@Tag(name = "Financeiro", description = "Livro-caixa da clinica (RF23-RF28)")
@SecurityRequirement(name = "bearerAuth")
public class FinanceiroController {

    private final LancamentoFinanceiroService lancamentoService;

    @PostMapping("/lancamentos")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Criar lancamento",
            description = "Sem profissionalUuid, o lancamento e da Clinica (geral). "
                    + "Com ele, o usuario precisa ser PROFISSIONAL ativo (RN05).")
    @ApiResponse(responseCode = "201", description = "Lancamento criado")
    @ApiResponse(responseCode = "403", description = "Apenas ADMIN (RN07)")
    @ApiResponse(responseCode = "422", description = "Dados invalidos ou profissional invalido")
    public ResponseEntity<LancamentoFinanceiroResponseDTO> criar(
            @Valid @RequestBody LancamentoFinanceiroRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(lancamentoService.criar(request));
    }

    @GetMapping("/lancamentos/{uuid}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Detalhar lancamento")
    @ApiResponse(responseCode = "200", description = "Lancamento encontrado")
    @ApiResponse(responseCode = "404", description = "Lancamento inexistente ou excluido")
    public ResponseEntity<LancamentoFinanceiroResponseDTO> buscar(@PathVariable UUID uuid) {
        return ResponseEntity.ok(lancamentoService.buscar(uuid));
    }

    @PutMapping("/lancamentos/{uuid}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Editar lancamento",
            description = "Registra quem alterou e quando (RF24).")
    @ApiResponse(responseCode = "200", description = "Lancamento atualizado")
    @ApiResponse(responseCode = "404", description = "Lancamento inexistente ou excluido")
    @ApiResponse(responseCode = "422", description = "Dados invalidos ou profissional invalido")
    public ResponseEntity<LancamentoFinanceiroResponseDTO> atualizar(
            @PathVariable UUID uuid,
            @Valid @RequestBody LancamentoFinanceiroRequestDTO request) {
        return ResponseEntity.ok(lancamentoService.atualizar(uuid, request));
    }

    @DeleteMapping("/lancamentos/{uuid}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Excluir lancamento",
            description = "Exclusao logica (RN10): sai das listagens e dos totais, "
                    + "mas fica no banco com autor e data da exclusao.")
    @ApiResponse(responseCode = "204", description = "Lancamento excluido")
    @ApiResponse(responseCode = "404", description = "Lancamento inexistente ou ja excluido")
    public ResponseEntity<Void> excluir(@PathVariable UUID uuid) {
        lancamentoService.excluir(uuid);
        return ResponseEntity.noContent().build();
    }
}
