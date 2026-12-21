package com.prontudigital.backend.financeiro.controladores;

import com.prontudigital.backend.compartilhado.documento.ArquivoGerado;
import com.prontudigital.backend.compartilhado.documento.FormatoExportacao;
import com.prontudigital.backend.financeiro.dto.FiltroLancamentos;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroRequestDTO;
import com.prontudigital.backend.financeiro.dto.LancamentoFinanceiroResponseDTO;
import com.prontudigital.backend.financeiro.dto.ListagemFinanceiraDTO;
import com.prontudigital.backend.financeiro.dto.ResumoFinanceiroDTO;
import com.prontudigital.backend.financeiro.enums.CategoriaLancamento;
import com.prontudigital.backend.financeiro.enums.FormaPagamento;
import com.prontudigital.backend.financeiro.enums.TipoLancamento;
import com.prontudigital.backend.financeiro.servicos.ConsultaFinanceiraService;
import com.prontudigital.backend.financeiro.servicos.ExportacaoFinanceiraService;
import com.prontudigital.backend.financeiro.servicos.LancamentoFinanceiroService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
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
    private final ConsultaFinanceiraService consultaService;
    private final ExportacaoFinanceiraService exportacaoService;

    // ── consultas (RF25-RF27) ────────────────────────────────────

    @GetMapping("/lancamentos")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Listar lancamentos com totais do filtro (RF25)",
            description = "Pagina ordenada da data mais recente para a mais antiga. Os totais "
                    + "cobrem o filtro inteiro, nao so a pagina. Parametro sort e ignorado.")
    @ApiResponse(responseCode = "200", description = "Pagina e totais")
    @ApiResponse(responseCode = "403", description = "Apenas ADMIN")
    @ApiResponse(responseCode = "422", description = "Periodo invertido ou vinculo invalido")
    public ResponseEntity<ListagemFinanceiraDTO> listar(
            @Parameter(description = "Inicio do periodo (inclusive)", example = "2026-12-01")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @Parameter(description = "Fim do periodo (inclusive)", example = "2026-12-31")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) TipoLancamento tipo,
            @RequestParam(required = false) CategoriaLancamento categoria,
            @RequestParam(required = false) FormaPagamento formaPagamento,
            @Parameter(description = "TODOS (padrao), CLINICA ou o uuid de um profissional")
            @RequestParam(required = false) String vinculo,
            @PageableDefault(size = 20) Pageable pageable) {
        FiltroLancamentos filtro = FiltroLancamentos.doAdmin(
                inicio, fim, tipo, categoria, formaPagamento, vinculo);
        return ResponseEntity.ok(consultaService.listar(filtro, pageable));
    }

    @GetMapping("/resumo")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Resumo financeiro do periodo (RF26)",
            description = "Consolidado, totais por forma de pagamento e por vinculo, com a "
                    + "linha da Clinica (geral) sempre presente. Aceita os mesmos filtros da lista.")
    @ApiResponse(responseCode = "200", description = "Resumo do recorte")
    @ApiResponse(responseCode = "403", description = "Apenas ADMIN")
    @ApiResponse(responseCode = "422", description = "Periodo invertido ou vinculo invalido")
    public ResponseEntity<ResumoFinanceiroDTO> resumir(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) TipoLancamento tipo,
            @RequestParam(required = false) CategoriaLancamento categoria,
            @RequestParam(required = false) FormaPagamento formaPagamento,
            @RequestParam(required = false) String vinculo) {
        FiltroLancamentos filtro = FiltroLancamentos.doAdmin(
                inicio, fim, tipo, categoria, formaPagamento, vinculo);
        return ResponseEntity.ok(consultaService.resumir(filtro));
    }

    @GetMapping("/meus-lancamentos")
    @PreAuthorize("hasRole('PROFISSIONAL')")
    @Operation(summary = "Lancamentos do profissional autenticado (RF27)",
            description = "Somente leitura. Nao aceita vinculo: o profissional vem do token, "
                    + "entao lancamentos da clinica e de outros profissionais nunca aparecem (RN08).")
    @ApiResponse(responseCode = "200", description = "Pagina e totais do proprio profissional")
    @ApiResponse(responseCode = "403", description = "Apenas PROFISSIONAL")
    @ApiResponse(responseCode = "422", description = "Periodo invertido")
    public ResponseEntity<ListagemFinanceiraDTO> listarMeus(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) TipoLancamento tipo,
            @RequestParam(required = false) CategoriaLancamento categoria,
            @RequestParam(required = false) FormaPagamento formaPagamento,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(consultaService.listarMeus(
                inicio, fim, tipo, categoria, formaPagamento, pageable));
    }

    // ── exportacao (RF28) ────────────────────────────────────────

    @GetMapping("/lancamentos/exportar")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Exportar lancamentos em PDF ou Excel (RF28)",
            description = "Mesmos filtros de GET /lancamentos. O arquivo traz todas as linhas "
                    + "do recorte (ate 5000) e os totais no rodape.")
    @ApiResponse(responseCode = "200", description = "Arquivo gerado")
    @ApiResponse(responseCode = "403", description = "Apenas ADMIN")
    @ApiResponse(responseCode = "422", description = "Filtro invalido ou recorte acima do limite")
    public ResponseEntity<byte[]> exportar(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) TipoLancamento tipo,
            @RequestParam(required = false) CategoriaLancamento categoria,
            @RequestParam(required = false) FormaPagamento formaPagamento,
            @RequestParam(required = false) String vinculo,
            @Parameter(description = "PDF ou XLSX")
            @RequestParam(defaultValue = "PDF") FormatoExportacao formato) {
        FiltroLancamentos filtro = FiltroLancamentos.doAdmin(
                inicio, fim, tipo, categoria, formaPagamento, vinculo);
        return download(exportacaoService.exportar(filtro, formato));
    }

    @GetMapping("/meus-lancamentos/exportar")
    @PreAuthorize("hasRole('PROFISSIONAL')")
    @Operation(summary = "Exportar os proprios lancamentos em PDF ou Excel (RF28)",
            description = "Mesma regra de escopo de /meus-lancamentos: so os do usuario do token.")
    @ApiResponse(responseCode = "200", description = "Arquivo gerado")
    @ApiResponse(responseCode = "403", description = "Apenas PROFISSIONAL")
    @ApiResponse(responseCode = "422", description = "Periodo invertido ou recorte acima do limite")
    public ResponseEntity<byte[]> exportarMeus(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) TipoLancamento tipo,
            @RequestParam(required = false) CategoriaLancamento categoria,
            @RequestParam(required = false) FormaPagamento formaPagamento,
            @Parameter(description = "PDF ou XLSX")
            @RequestParam(defaultValue = "PDF") FormatoExportacao formato) {
        return download(exportacaoService.exportarMeus(
                inicio, fim, tipo, categoria, formaPagamento, formato));
    }

    private ResponseEntity<byte[]> download(ArquivoGerado arquivo) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(arquivo.nomeArquivo())
                                .build()
                                .toString())
                .contentType(MediaType.parseMediaType(arquivo.contentType()))
                .body(arquivo.conteudo());
    }

    // ── cadastro (RF23/RF24) ─────────────────────────────────────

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
