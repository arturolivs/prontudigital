package com.prontudigital.backend.compartilhado.documento;

import org.openpdf.text.*;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Envolve o OpenPDF para o formato de documento usado no sistema
 * (RF17 e RF21): cabecalho da clinica, titulo, blocos de conteudo e rodape
 * com data de emissao.
 *
 * <p>Uso encadeado, fechando com {@link #gerar()}:
 * <pre>{@code
 * byte[] pdf = new PdfBuilder("Relatorio de atendimentos")
 *         .subtitulo("01/07/2026 a 31/07/2026")
 *         .tabela(List.of("Data", "Paciente"), linhas)
 *         .gerar();
 * }</pre>
 */
public class PdfBuilder {

    /** Altura da logo no cabecalho, em pontos. A largura acompanha a proporcao. */
    private static final float ALTURA_LOGO = 38f;

    private static final DateTimeFormatter DATA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

    private static final Color COR_CABECALHO = new Color(37, 99, 235);
    private static final Color COR_LINHA_ALTERNADA = new Color(248, 250, 252);
    private static final Color COR_TEXTO_SUAVE = new Color(100, 116, 139);

    private static final Font FONTE_TITULO =
            FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, Color.BLACK);
    private static final Font FONTE_SUBTITULO =
            FontFactory.getFont(FontFactory.HELVETICA, 10, COR_TEXTO_SUAVE);
    private static final Font FONTE_SECAO =
            FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.BLACK);
    private static final Font FONTE_SUBSECAO =
            FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, COR_CABECALHO);
    private static final Font FONTE_TEXTO =
            FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
    private static final Font FONTE_TABELA_CABECALHO =
            FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
    private static final Font FONTE_TABELA =
            FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);
    private static final Font FONTE_RODAPE =
            FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8, COR_TEXTO_SUAVE);

    private final Document documento;
    private final ByteArrayOutputStream saida = new ByteArrayOutputStream();
    private final MarcaDocumento marca;

    public PdfBuilder(MarcaDocumento marca, String titulo) {
        this(marca, titulo, false);
    }

    /** {@code paisagem} vale a pena para tabelas com muitas colunas. */
    public PdfBuilder(MarcaDocumento marca, String titulo, boolean paisagem) {
        this.marca = marca;
        Rectangle pagina = paisagem ? PageSize.A4.rotate() : PageSize.A4;
        this.documento = new Document(pagina, 42, 42, 42, 36);
        PdfWriter.getInstance(documento, saida);
        documento.open();

        montarCabecalho();

        Paragraph paragrafoTitulo = new Paragraph(titulo, FONTE_TITULO);
        paragrafoTitulo.setSpacingAfter(4);
        adicionar(paragrafoTitulo);
    }

    /**
     * Logo a esquerda e identificacao a direita. Sem logo, cai para so texto —
     * uma instalacao recem-configurada ainda gera documento apresentavel.
     */
    private void montarCabecalho() {
        Paragraph identificacao = new Paragraph(marca.nome(), FONTE_SECAO);

        if (marca.linhaContato() != null && !marca.linhaContato().isBlank()) {
            identificacao.add(new Chunk("\n" + marca.linhaContato(), FONTE_SUBTITULO));
        }

        if (!marca.temLogo()) {
            identificacao.setSpacingAfter(2);
            adicionar(identificacao);
            return;
        }

        try {
            Image logo = Image.getInstance(marca.logo());
            logo.scaleToFit(ALTURA_LOGO * 3, ALTURA_LOGO);

            PdfPTable cabecalho = new PdfPTable(new float[]{1f, 4f});
            cabecalho.setWidthPercentage(100);
            cabecalho.setSpacingAfter(6);

            cabecalho.addCell(celulaSemBorda(new PdfPCell(logo, false)));

            PdfPCell texto = new PdfPCell(identificacao);
            texto.setVerticalAlignment(Element.ALIGN_MIDDLE);
            cabecalho.addCell(celulaSemBorda(texto));

            documento.add(cabecalho);
        } catch (Exception e) {
            // Logo corrompida ou em formato que o OpenPDF nao le: o documento
            // e o que importa, entao segue sem imagem em vez de falhar a
            // emissao de um atestado ou relatorio.
            identificacao.setSpacingAfter(2);
            adicionar(identificacao);
        }
    }

    private PdfPCell celulaSemBorda(PdfPCell celula) {
        celula.setBorder(Rectangle.NO_BORDER);
        celula.setPaddingBottom(4);
        return celula;
    }

    public PdfBuilder subtitulo(String texto) {
        if (texto == null || texto.isBlank()) {
            return this;
        }
        Paragraph p = new Paragraph(texto, FONTE_SUBTITULO);
        p.setSpacingAfter(14);
        return adicionar(p);
    }

    public PdfBuilder secao(String titulo) {
        Paragraph p = new Paragraph(titulo, FONTE_SECAO);
        p.setSpacingBefore(12);
        p.setSpacingAfter(6);
        return adicionar(p);
    }

    /**
     * Titulo de segundo nivel, dentro de uma {@link #secao(String)} — ex.: os
     * grupos de uma ficha dentro de cada atendimento do prontuario.
     */
    public PdfBuilder subsecao(String titulo) {
        Paragraph p = new Paragraph(titulo, FONTE_SUBSECAO);
        p.setSpacingBefore(8);
        p.setSpacingAfter(4);
        return adicionar(p);
    }

    public PdfBuilder paragrafo(String texto) {
        Paragraph p = new Paragraph(texto == null ? "" : texto, FONTE_TEXTO);
        p.setSpacingAfter(6);
        p.setAlignment(Element.ALIGN_JUSTIFIED);
        return adicionar(p);
    }

    /** Par rotulo/valor, um por linha — usado nos resumos e no atestado. */
    public PdfBuilder campo(String rotulo, String valor) {
        Paragraph p = new Paragraph();
        p.add(new Chunk(rotulo + ": ", FONTE_SECAO));
        p.add(new Chunk(valor == null ? "—" : valor, FONTE_TEXTO));
        p.setSpacingAfter(4);
        return adicionar(p);
    }

    public PdfBuilder tabela(List<String> colunas, List<List<String>> linhas) {
        PdfPTable tabela = new PdfPTable(colunas.size());
        tabela.setWidthPercentage(100);
        tabela.setSpacingBefore(8);

        for (String coluna : colunas) {
            PdfPCell celula = new PdfPCell(new Phrase(coluna, FONTE_TABELA_CABECALHO));
            celula.setBackgroundColor(COR_CABECALHO);
            celula.setPadding(6);
            celula.setBorderWidth(0);
            tabela.addCell(celula);
        }

        boolean alternada = false;
        for (List<String> linha : linhas) {
            for (String valor : linha) {
                PdfPCell celula = new PdfPCell(
                        new Phrase(valor == null ? "—" : valor, FONTE_TABELA));
                celula.setPadding(5);
                celula.setBorderWidth(0);
                celula.setBorderWidthBottom(0.5f);
                celula.setBorderColorBottom(new Color(226, 232, 240));
                if (alternada) {
                    celula.setBackgroundColor(COR_LINHA_ALTERNADA);
                }
                tabela.addCell(celula);
            }
            alternada = !alternada;
        }

        return adicionar(tabela);
    }

    /** Linha de assinatura do profissional — exigida no atestado (RF17). */
    public PdfBuilder assinatura(String nome, String registro) {
        Paragraph espaco = new Paragraph(" ");
        espaco.setSpacingBefore(40);
        adicionar(espaco);

        Paragraph linha = new Paragraph("_________________________________________",
                FONTE_TEXTO);
        linha.setAlignment(Element.ALIGN_CENTER);
        adicionar(linha);

        Paragraph identificacao = new Paragraph(
                registro == null || registro.isBlank() ? nome : nome + " — " + registro,
                FONTE_SUBTITULO);
        identificacao.setAlignment(Element.ALIGN_CENTER);
        return adicionar(identificacao);
    }

    public byte[] gerar() {
        // Rodape configurado pela clinica (ex.: responsavel tecnico e COREN),
        // acima da linha automatica de emissao.
        if (marca.rodape() != null && !marca.rodape().isBlank()) {
            Paragraph personalizado = new Paragraph(marca.rodape(), FONTE_RODAPE);
            personalizado.setSpacingBefore(24);
            adicionar(personalizado);
        }

        Paragraph rodape = new Paragraph(
                "Emitido em " + LocalDateTime.now().format(DATA_HORA) + " por " + marca.nome(),
                FONTE_RODAPE);
        rodape.setSpacingBefore(marca.rodape() == null || marca.rodape().isBlank() ? 24 : 4);
        rodape.setAlignment(Element.ALIGN_RIGHT);
        adicionar(rodape);

        documento.close();
        return saida.toByteArray();
    }

    /**
     * O OpenPDF declara {@link DocumentException} nos {@code add}, mas aqui
     * escrevemos num buffer em memoria — falha só aconteceria por bug de
     * montagem, que nao e recuperavel em runtime.
     */
    private PdfBuilder adicionar(Element elemento) {
        try {
            documento.add(elemento);
        } catch (DocumentException e) {
            throw new IllegalStateException("Falha ao montar o PDF", e);
        }
        return this;
    }
}
