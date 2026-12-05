package escala;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.ComparisonOperator;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.FontFormatting;
import org.apache.poi.ss.usermodel.PatternFormatting;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.util.AreaReference;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFConditionalFormattingRule;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFFormulaEvaluator;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFSheetConditionalFormatting;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.STCellType;

/**
 * Preenche a planilha "Escala de folgas 5x2.xlsx" (a da raiz do repositório, embutida no
 * programa) com a escala montada no aplicativo. Os modelos da pasta templates/ não são usados.
 *
 * <p>Cores, fontes, bordas, larguras e a configuração de impressão vêm da própria planilha:
 * cada aba de setor é refeita no mesmo layout, com quantos dias, horários e funcionários a
 * escala tiver. As abas COMO USAR e RESUMO são atualizadas com os dados da escala.
 */
public final class PlanilhaEscala {

    /** A planilha da raiz do repositório, copiada para dentro do programa na compilação. */
    public static final String MODELO = "/escala/app/Escala de folgas 5x2.xlsx";

    static final String ABA_INSTRUCOES = "COMO USAR";
    static final String ABA_RESUMO = "RESUMO";

    private static final Locale PT = Locale.forLanguageTag("pt-BR");
    private static final String[] SEMANA = {"SEG", "TER", "QUA", "QUI", "SEX", "SÁB", "DOM"};
    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Pattern PERIODO = Pattern.compile("\\d{2}/\\d{2}/\\d{4} a \\d{2}/\\d{2}/\\d{4}");
    private static final String SEP = "   ·   ";

    private final XSSFWorkbook wb;
    private final DadosEscala d;
    private final List<LocalDate> datas;
    private Estilos e;

    PlanilhaEscala(XSSFWorkbook wb, DadosEscala dados) {
        this.wb = wb;
        this.d = dados;
        this.datas = dados.datas();
    }

    /** Gera a planilha preenchida e grava em {@code saida}. */
    public static void gerar(DadosEscala dados, OutputStream saida) throws IOException {
        try (InputStream in = abrirModelo(); XSSFWorkbook wb = new XSSFWorkbook(in)) {
            new PlanilhaEscala(wb, dados).preencher();
            wb.write(saida);
        }
    }

    static InputStream abrirModelo() throws IOException {
        InputStream in = PlanilhaEscala.class.getResourceAsStream(MODELO);
        if (in == null) {
            throw new IOException("A planilha modelo não está dentro do programa: " + MODELO);
        }
        return in;
    }

    void preencher() {
        List<DadosEscala.Setor> setores = d.setores().stream()
                .filter(s -> s.blocos().stream().anyMatch(b -> !b.funcionarios().isEmpty()))
                .toList();
        if (setores.isEmpty()) {
            throw new IllegalArgumentException("Nenhum setor com funcionários para imprimir.");
        }
        XSSFSheet base = null;
        for (int i = 0; i < wb.getNumberOfSheets() && base == null; i++) {
            if (linhaCabecalho(wb.getSheetAt(i)) >= 0) {
                base = wb.getSheetAt(i);
            }
        }
        if (base == null) {
            throw new IllegalStateException("A planilha modelo não tem nenhuma aba de setor.");
        }
        e = new Estilos(wb, base);

        List<XSSFSheet> abas = new ArrayList<>();
        for (DadosEscala.Setor s : setores) {
            XSSFSheet aba = abaDoSetor(s.nome());
            if (aba == null) {
                aba = wb.cloneSheet(wb.getSheetIndex(base), WorkbookUtil.createSafeSheetName(s.nome()));
            }
            abas.add(aba);
        }
        for (int i = wb.getNumberOfSheets() - 1; i >= 0; i--) {
            XSSFSheet aba = wb.getSheetAt(i);
            if (linhaCabecalho(aba) >= 0 && !abas.contains(aba)) {
                wb.removeSheetAt(i);
            }
        }
        for (int i = 0; i < abas.size(); i++) {
            preencherSetor(abas.get(i), setores.get(i));
        }

        int pos = 0;
        if (wb.getSheet(ABA_INSTRUCOES) != null) {
            wb.setSheetOrder(ABA_INSTRUCOES, pos++);
        }
        for (XSSFSheet aba : abas) {
            wb.setSheetOrder(aba.getSheetName(), pos++);
        }
        if (wb.getSheet(ABA_RESUMO) != null) {
            wb.setSheetOrder(ABA_RESUMO, pos);
        }
        preencherInstrucoes(setores);
        preencherResumo(setores);

        for (int i = 0; i < wb.getNumberOfSheets(); i++) {
            wb.getSheetAt(i).setSelected(false);
        }
        wb.setActiveSheet(0);
        wb.setFirstVisibleTab(0);
        wb.getSheetAt(0).setSelected(true);
        wb.setForceFormulaRecalculation(true);
        XSSFFormulaEvaluator.evaluateAllFormulaCells(wb);
    }

    private XSSFSheet abaDoSetor(String setor) {
        String nome = WorkbookUtil.createSafeSheetName(setor);
        for (int i = 0; i < wb.getNumberOfSheets(); i++) {
            XSSFSheet aba = wb.getSheetAt(i);
            if (aba.getSheetName().equalsIgnoreCase(nome) && linhaCabecalho(aba) >= 0) {
                return aba;
            }
        }
        return null;
    }

    /** Linha do cabeçalho "Nº / FUNCIONÁRIO / datas" de uma aba de setor, ou -1. */
    static int linhaCabecalho(XSSFSheet aba) {
        for (int r = 0; r <= Math.min(aba.getLastRowNum(), 15); r++) {
            Row row = aba.getRow(r);
            if (row != null && "FUNCIONÁRIO".equalsIgnoreCase(texto(row.getCell(1)))) {
                return r;
            }
        }
        return -1;
    }

    // ---------------------------------------------------------------- abas de setor

    private void preencherSetor(XSSFSheet aba, DadosEscala.Setor setor) {
        int h = linhaCabecalho(aba);
        int n = datas.size();
        int ultimaCol = 1 + n;

        while (aba.getNumMergedRegions() > 0) {
            aba.removeMergedRegion(0);
        }
        XSSFSheetConditionalFormatting cf = aba.getSheetConditionalFormatting();
        while (cf.getNumConditionalFormattings() > 0) {
            cf.removeConditionalFormatting(0);
        }
        for (int r = aba.getLastRowNum(); r >= h + 2; r--) {
            Row row = aba.getRow(r);
            if (row != null) {
                aba.removeRow(row);
            }
        }
        for (int r = 0; r <= h + 1; r++) {
            Row row = aba.getRow(r);
            if (row == null) {
                continue;
            }
            for (int c = row.getLastCellNum() - 1; c > ultimaCol; c--) {
                Cell cel = row.getCell(c);
                if (cel != null) {
                    row.removeCell(cel);
                }
            }
        }

        String titulo = texto(celula(aba, 0, 0, null));
        int traco = titulo.indexOf(" — ");
        String prefixo = traco > 0 ? titulo.substring(0, traco) : "ESCALA DE FOLGAS 5x2";
        celula(aba, 0, 0, e.titulo).setCellValue(prefixo + " — " + setor.nome().toUpperCase(PT));
        celula(aba, 1, 0, e.subtitulo).setCellValue(subtitulo(setor));
        aba.addMergedRegion(new CellRangeAddress(0, 0, 0, ultimaCol));
        aba.addMergedRegion(new CellRangeAddress(1, 1, 0, ultimaCol));

        for (int i = 0; i < n; i++) {
            LocalDate dia = datas.get(i);
            boolean dom = dia.getDayOfWeek() == DayOfWeek.SUNDAY;
            celula(aba, h, 2 + i, dom ? e.cabDataDom : e.cabData).setCellValue(dia.format(DIA_MES));
            celula(aba, h + 1, 2 + i, dom ? e.semanaDom : e.semana)
                    .setCellValue(SEMANA[dia.getDayOfWeek().getValue() - 1]);
            aba.setColumnWidth(2 + i, e.larguraDia);
        }

        int r = h + 2;
        for (DadosEscala.Bloco bloco : setor.blocos()) {
            List<DadosEscala.Funcionario> pessoas = bloco.funcionarios();
            if (pessoas.isEmpty()) {
                continue;
            }
            DadosEscala.Horario hor = d.horario(bloco.horario());
            linha(aba, r).setHeightInPoints(e.alturaBloco);
            celula(aba, r, 0, e.bloco).setCellValue(String.join("  ·  ",
                    nomeTurno(hor).toUpperCase(PT), horas(hor), intervalo(hor)));
            aba.addMergedRegion(new CellRangeAddress(r, r, 0, ultimaCol));
            r++;

            int primeira = r;
            int num = 1;
            for (DadosEscala.Funcionario f : pessoas) {
                celula(aba, r, 0, e.num).setCellValue(num++);
                celula(aba, r, 1, e.nome).setCellValue(f.nome());
                for (int i = 0; i < n; i++) {
                    boolean dom = datas.get(i).getDayOfWeek() == DayOfWeek.SUNDAY;
                    char c = f.dia(i);
                    Cell cel = celula(aba, r, 2 + i, e.dia(c, dom));
                    if (c == 'F') {
                        cel.setCellValue("X");
                    } else if (c == 'V') {
                        cel.setCellValue("FÉR");
                    }
                }
                r++;
            }

            celula(aba, r, 0, e.somaVazio);
            celula(aba, r, 1, e.somaRotulo).setCellValue("Trabalhando no dia (mínimo " + bloco.minimo() + ")");
            for (int i = 0; i < n; i++) {
                boolean dom = datas.get(i).getDayOfWeek() == DayOfWeek.SUNDAY;
                String col = CellReference.convertNumToColString(2 + i);
                celula(aba, r, 2 + i, dom ? e.somaDom : e.soma).setCellFormula(
                        pessoas.size() + "-COUNTA(" + col + (primeira + 1) + ":" + col + r + ")");
            }
            if (bloco.minimo() > 0) {
                alertaAbaixoDoMinimo(aba, r, ultimaCol, bloco.minimo());
            }
            r += 2;
        }

        aba.createFreezePane(2, h + 2);
        aba.setRepeatingRows(new CellRangeAddress(0, h + 1, -1, -1));
        aba.setRepeatingColumns(new CellRangeAddress(-1, -1, 0, 1));
    }

    private void alertaAbaixoDoMinimo(XSSFSheet aba, int r, int ultimaCol, int minimo) {
        XSSFSheetConditionalFormatting cf = aba.getSheetConditionalFormatting();
        XSSFConditionalFormattingRule regra =
                cf.createConditionalFormattingRule(ComparisonOperator.LT, String.valueOf(minimo));
        PatternFormatting fundo = regra.createPatternFormatting();
        fundo.setFillPattern(PatternFormatting.SOLID_FOREGROUND);
        fundo.setFillForegroundColor(e.alertaFundo);
        fundo.setFillBackgroundColor(e.alertaFundo);
        FontFormatting fonte = regra.createFontFormatting();
        fonte.setFontColor(e.alertaFonte);
        fonte.setFontStyle(false, true);
        cf.addConditionalFormatting(new CellRangeAddress[] {new CellRangeAddress(r, r, 2, ultimaCol)}, regra);
    }

    private String subtitulo(DadosEscala.Setor setor) {
        StringBuilder s = new StringBuilder(periodo())
                .append(SEP).append("X = folga")
                .append(SEP).append("FÉR = férias")
                .append(SEP).append("coluna amarela = domingo");
        for (DadosEscala.Bloco b : setor.blocos()) {
            if (!b.funcionarios().isEmpty()) {
                DadosEscala.Horario h = d.horario(b.horario());
                s.append(SEP).append(h.nome().toLowerCase(PT)).append(' ').append(horas(h));
            }
        }
        return s.toString();
    }

    // ---------------------------------------------------------------- COMO USAR

    private void preencherInstrucoes(List<DadosEscala.Setor> setores) {
        XSSFSheet aba = wb.getSheet(ABA_INSTRUCOES);
        if (aba == null) {
            return;
        }
        int primeiroTurno = -1;
        int turnos = 0;
        for (int r = 0; r <= aba.getLastRowNum(); r++) {
            if (texto(cel(aba, r, 1)).toLowerCase(PT).startsWith("turno")) {
                if (primeiroTurno < 0) {
                    primeiroTurno = r;
                }
                if (r == primeiroTurno + turnos) {
                    turnos++;
                }
            }
        }
        if (primeiroTurno >= 0) {
            CellStyle rotulo = cel(aba, primeiroTurno, 1).getCellStyle();
            Cell valor = cel(aba, primeiroTurno, 2);
            CellStyle texto = valor == null ? null : valor.getCellStyle();
            int k = d.horarios().size();
            int depois = primeiroTurno + turnos;
            if (k != turnos && depois <= aba.getLastRowNum()) {
                aba.shiftRows(depois, aba.getLastRowNum(), k - turnos, true, false);
            }
            for (int j = 0; j < k; j++) {
                DadosEscala.Horario h = d.horarios().get(j);
                String nome = nomeTurno(h);
                celula(aba, primeiroTurno + j, 1, rotulo)
                        .setCellValue(Character.toUpperCase(nome.charAt(0)) + nome.substring(1));
                celula(aba, primeiroTurno + j, 2, texto).setCellValue(
                        h.pausa() > 0 ? horas(h) + " com " + intervalo(h) : horas(h) + ", sem intervalo");
            }
        }

        int total = setores.stream().flatMap(s -> s.blocos().stream())
                .mapToInt(b -> b.funcionarios().size()).sum();
        for (int r = 0; r <= aba.getLastRowNum(); r++) {
            Cell b = cel(aba, r, 1);
            String t = texto(b);
            if (PERIODO.matcher(t).matches()) {
                b.setCellValue(periodo());
            } else if (t.equalsIgnoreCase("Uma aba por setor")) {
                celula(aba, r, 2, null).setCellValue(String.join("  ·  ",
                        setores.stream().map(DadosEscala.Setor::nome).toList()));
            } else if (t.equalsIgnoreCase("Jornada")) {
                celula(aba, r, 2, null).setCellValue(d.fase() + " h por semana · "
                        + duracao(d.fase() * 60 / 5) + " por dia · 5 dias de trabalho, 2 de folga");
            } else if (t.equalsIgnoreCase("Funcionários")) {
                celula(aba, r, 2, null).setCellValue(total + " no total");
            } else if (t.equalsIgnoreCase("Domingo") && texto(cel(aba, r, 2)).contains("Mulheres")) {
                celula(aba, r, 2, null).setCellValue("Homens folgam 1 a cada 3 domingos. Mulheres, "
                        + (d.domf() == 2 ? "1 a cada 2 semanas" : "1 por mês")
                        + ", conforme a configuração escolhida.");
            }
        }

        int idx = wb.getSheetIndex(aba);
        String area = wb.getPrintArea(idx);
        if (area != null) {
            AreaReference ref = new AreaReference(area.substring(area.indexOf('!') + 1),
                    SpreadsheetVersion.EXCEL2007);
            wb.setPrintArea(idx, ref.getFirstCell().getCol(), ref.getLastCell().getCol(),
                    0, aba.getLastRowNum());
        }
    }

    // ---------------------------------------------------------------- RESUMO

    private void preencherResumo(List<DadosEscala.Setor> setores) {
        XSSFSheet aba = wb.getSheet(ABA_RESUMO);
        if (aba == null) {
            return;
        }
        int h = -1;
        for (int r = 0; r <= Math.min(aba.getLastRowNum(), 20) && h < 0; r++) {
            if ("SETOR".equalsIgnoreCase(texto(cel(aba, r, 0)))) {
                h = r;
            }
        }
        if (h < 0) {
            return;
        }
        CellStyle cab = estiloOu(aba, h, 0, null);
        CellStyle[] esq = {estiloOu(aba, h + 1, 0, null), estiloOu(aba, h + 2, 0, estiloOu(aba, h + 1, 0, null))};
        CellStyle[] meio = {estiloOu(aba, h + 1, 1, null), estiloOu(aba, h + 2, 1, estiloOu(aba, h + 1, 1, null))};
        Map<String, Integer> larguras = new HashMap<>();
        Row cabecalho = aba.getRow(h);
        for (int c = 0; c < cabecalho.getLastCellNum(); c++) {
            larguras.put(texto(cabecalho.getCell(c)).toUpperCase(PT), aba.getColumnWidth(c));
        }
        int larguraTurno = larguras.getOrDefault("MANHÃ", 11 * 256);

        for (int r = aba.getLastRowNum(); r >= h; r--) {
            Row row = aba.getRow(r);
            if (row != null) {
                aba.removeRow(row);
            }
        }

        List<String> colunas = new ArrayList<>(List.of("SETOR", "PESSOAS"));
        d.horarios().forEach(x -> colunas.add(x.nome().toUpperCase(PT)));
        colunas.addAll(List.of("MÍN. POR TURNO", "HOMENS / MULHERES", "SITUAÇÃO"));
        for (int c = 0; c < colunas.size(); c++) {
            celula(aba, h, c, cab).setCellValue(colunas.get(c));
            boolean turno = c >= 2 && c < 2 + d.horarios().size();
            aba.setColumnWidth(c, turno ? larguraTurno : larguras.getOrDefault(colunas.get(c), 16 * 256));
        }

        int r = h + 1;
        for (DadosEscala.Setor s : setores) {
            int faixa = (r - h - 1) % 2;
            int c = 0;
            int pessoas = 0;
            int mulheres = 0;
            List<String> minimos = new ArrayList<>();
            List<Integer> valoresMinimos = new ArrayList<>();
            List<String> faltas = new ArrayList<>();
            int falta = 0;
            celula(aba, r, c++, esq[faixa]).setCellValue(s.nome());
            Cell celPessoas = celula(aba, r, c++, meio[faixa]);
            for (DadosEscala.Horario hor : d.horarios()) {
                DadosEscala.Bloco b = s.blocos().stream().filter(x -> x.horario().equals(hor.id()))
                        .findFirst().orElse(null);
                int q = b == null ? 0 : b.funcionarios().size();
                celula(aba, r, c++, meio[faixa]).setCellValue(q);
                pessoas += q;
                if (b != null) {
                    mulheres += (int) b.funcionarios().stream().filter(f -> "F".equals(f.sexo())).count();
                    if (q > 0 || b.minimo() > 0) {
                        minimos.add(hor.nome() + " " + b.minimo());
                        valoresMinimos.add(b.minimo());
                    }
                    int f = Math.max(0, b.preciso() - q);
                    if (f > 0) {
                        faltas.add(hor.nome() + " " + f);
                        falta += f;
                    }
                }
            }
            celPessoas.setCellValue(pessoas);
            Cell celMin = celula(aba, r, c++, meio[faixa]);
            if (valoresMinimos.stream().distinct().count() == 1) {
                celMin.setCellValue(valoresMinimos.get(0));
            } else {
                celMin.setCellValue(String.join(" · ", minimos));
            }
            celula(aba, r, c++, meio[faixa]).setCellValue((pessoas - mulheres) + " / " + mulheres);
            String situacao = falta == 0 ? "Quadro completo"
                    : (falta == 1 ? "Falta 1 colaborador" : "Faltam " + falta + " colaboradores")
                    + (d.horarios().size() > 1 ? " (" + String.join(", ", faltas) + ")" : "");
            celula(aba, r, c, esq[faixa]).setCellValue(situacao);
            r++;
        }
        aba.createFreezePane(0, h + 1);
    }

    // ---------------------------------------------------------------- textos

    private String periodo() {
        return datas.get(0).format(DATA) + " a " + datas.get(datas.size() - 1).format(DATA);
    }

    /** "turno da manhã", "turno da tarde", "turno Intermediário"... */
    static String nomeTurno(DadosEscala.Horario h) {
        String n = h.nome();
        String m = n.toLowerCase(PT);
        if (m.equals("manhã") || m.equals("tarde") || m.equals("noite")) {
            return "turno da " + m;
        }
        return "turno " + n;
    }

    static String horas(DadosEscala.Horario h) {
        return hm(h.ini()) + " às " + hm(h.fim());
    }

    static String intervalo(DadosEscala.Horario h) {
        int p = h.pausa();
        if (p <= 0) {
            return "sem intervalo";
        }
        if (p % 60 == 0) {
            return (p / 60) + " h de intervalo";
        }
        return (p < 60 ? p + " min" : duracao(p)) + " de intervalo";
    }

    /** 504 -> "8h24", 480 -> "8 h". */
    static String duracao(int minutos) {
        int m = minutos % 60;
        return m == 0 ? (minutos / 60) + " h" : (minutos / 60) + "h" + String.format("%02d", m);
    }

    static String hm(int minutos) {
        return String.format("%02d:%02d", minutos / 60, minutos % 60);
    }

    // ---------------------------------------------------------------- células

    static String texto(Cell c) {
        if (c == null) {
            return "";
        }
        if (c.getCellType() == CellType.STRING) {
            return c.getStringCellValue().trim();
        }
        if (c.getCellType() == CellType.NUMERIC) {
            return String.valueOf(c.getNumericCellValue());
        }
        return "";
    }

    private static Cell cel(XSSFSheet aba, int r, int c) {
        if (r < 0 || c < 0) {
            return null;
        }
        Row row = aba.getRow(r);
        return row == null ? null : row.getCell(c);
    }

    private static CellStyle estiloOu(XSSFSheet aba, int r, int c, CellStyle padrao) {
        Cell x = cel(aba, r, c);
        return x == null ? padrao : x.getCellStyle();
    }

    private static Row linha(XSSFSheet aba, int r) {
        Row row = aba.getRow(r);
        return row == null ? aba.createRow(r) : row;
    }

    private static Cell celula(XSSFSheet aba, int r, int c, CellStyle estilo) {
        Row row = linha(aba, r);
        Cell cel = row.getCell(c);
        if (cel == null) {
            cel = row.createCell(c);
        } else if (((XSSFCell) cel).getCTCell().getT() == STCellType.INLINE_STR) {
            // A planilha modelo guarda os textos "em linha". O POI escreve o valor novo sem
            // apagar o texto antigo, que é o que o Excel mostra. Esvaziar a célula antes resolve.
            cel.setBlank();
        }
        if (estilo != null) {
            cel.setCellStyle(estilo);
        }
        return cel;
    }

    // ---------------------------------------------------------------- estilos do modelo

    /** Os estilos de cada tipo de célula, lidos das abas de setor da planilha modelo. */
    static final class Estilos {
        CellStyle titulo, subtitulo, cabData, cabDataDom, semana, semanaDom, bloco, num, nome;
        CellStyle trabalho, trabalhoDom, folga, folgaDom, ferias, feriasDom;
        CellStyle somaVazio, somaRotulo, soma, somaDom;
        float alturaBloco = 20;
        int larguraDia;
        XSSFColor alertaFundo = cor("C0392B");
        XSSFColor alertaFonte = cor("FFFFFF");

        Estilos(XSSFWorkbook wb, XSSFSheet base) {
            int h = linhaCabecalho(base);
            int dom = colunaDomingo(base, h);
            titulo = estiloOu(base, 0, 0, null);
            subtitulo = estiloOu(base, 1, 0, null);
            cabData = estiloOu(base, h, 2, null);
            cabDataDom = estiloOu(base, h, dom, cabData);
            semana = estiloOu(base, h + 1, 2, null);
            semanaDom = estiloOu(base, h + 1, dom, semana);
            larguraDia = base.getColumnWidth(2);

            for (int s = 0; s < wb.getNumberOfSheets(); s++) {
                XSSFSheet aba = wb.getSheetAt(s);
                int hh = linhaCabecalho(aba);
                if (hh < 0) {
                    continue;
                }
                int dd = colunaDomingo(aba, hh);
                for (int r = hh + 2; r <= aba.getLastRowNum(); r++) {
                    Row row = aba.getRow(r);
                    if (row == null) {
                        continue;
                    }
                    Cell a = row.getCell(0);
                    String rotulo = texto(row.getCell(1));
                    if (a != null && a.getCellType() == CellType.STRING && !texto(a).isEmpty() && rotulo.isEmpty()) {
                        if (bloco == null) {
                            bloco = a.getCellStyle();
                            alturaBloco = row.getHeightInPoints();
                        }
                    } else if (rotulo.startsWith("Trabalhando")) {
                        if (somaRotulo == null) {
                            somaVazio = estiloOu(aba, r, 0, null);
                            somaRotulo = row.getCell(1).getCellStyle();
                            soma = estiloOu(aba, r, 2, null);
                            somaDom = estiloOu(aba, r, dd, soma);
                        }
                    } else if (a != null && a.getCellType() == CellType.NUMERIC) {
                        if (num == null) {
                            num = a.getCellStyle();
                            nome = estiloOu(aba, r, 1, null);
                        }
                        for (int c = 2; c < row.getLastCellNum(); c++) {
                            Cell x = row.getCell(c);
                            if (x == null) {
                                continue;
                            }
                            boolean ehDom = c == dd;
                            String v = texto(x);
                            if (v.isEmpty()) {
                                if (ehDom && trabalhoDom == null) trabalhoDom = x.getCellStyle();
                                if (!ehDom && trabalho == null) trabalho = x.getCellStyle();
                            } else if (v.equals("X")) {
                                if (ehDom && folgaDom == null) folgaDom = x.getCellStyle();
                                if (!ehDom && folga == null) folga = x.getCellStyle();
                            } else if (v.startsWith("F")) {
                                if (ehDom && feriasDom == null) feriasDom = x.getCellStyle();
                                if (!ehDom && ferias == null) ferias = x.getCellStyle();
                            }
                        }
                    }
                }
                lerCoresDoAlerta(aba);
            }

            if (trabalhoDom == null && trabalho != null && semanaDom != null) {
                trabalhoDom = comFundo(wb, trabalho, (XSSFCellStyle) semanaDom);
            }
            if (ferias == null && folga != null) {
                XSSFCellStyle f = wb.createCellStyle();
                f.cloneStyleFrom(folga);
                f.setFillForegroundColor(cor("CFE0F5"));
                f.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                XSSFFont fonte = wb.createFont();
                fonte.setBold(true);
                fonte.setFontHeightInPoints((short) 8);
                fonte.setColor(cor("1E5AA8"));
                f.setFont(fonte);
                ferias = f;
            }
            folgaDom = folgaDom != null ? folgaDom : folga;
            feriasDom = feriasDom != null ? feriasDom : ferias;
            trabalhoDom = trabalhoDom != null ? trabalhoDom : trabalho;
            somaDom = somaDom != null ? somaDom : soma;
        }

        CellStyle dia(char c, boolean domingo) {
            return switch (c) {
                case 'F' -> domingo ? folgaDom : folga;
                case 'V' -> domingo ? feriasDom : ferias;
                default -> domingo ? trabalhoDom : trabalho;
            };
        }

        private boolean coresLidas;

        private void lerCoresDoAlerta(XSSFSheet aba) {
            XSSFSheetConditionalFormatting cf = aba.getSheetConditionalFormatting();
            if (coresLidas || cf.getNumConditionalFormattings() == 0) {
                return;
            }
            XSSFConditionalFormattingRule regra = cf.getConditionalFormattingAt(0).getRule(0);
            if (regra.getPatternFormatting() != null) {
                XSSFColor fg = (XSSFColor) regra.getPatternFormatting().getFillForegroundColorColor();
                XSSFColor bg = (XSSFColor) regra.getPatternFormatting().getFillBackgroundColorColor();
                XSSFColor c = util(fg) ? fg : util(bg) ? bg : null;
                if (c != null) {
                    alertaFundo = c;
                }
            }
            if (regra.getFontFormatting() != null && util((XSSFColor) regra.getFontFormatting().getFontColor())) {
                alertaFonte = (XSSFColor) regra.getFontFormatting().getFontColor();
            }
            coresLidas = true;
        }

        private static boolean util(XSSFColor c) {
            if (c == null || c.getRGB() == null) {
                return false;
            }
            byte[] rgb = c.getRGB();
            return rgb[0] != 0 || rgb[1] != 0 || rgb[2] != 0;
        }

        private static int colunaDomingo(XSSFSheet aba, int h) {
            Row row = aba.getRow(h + 1);
            if (row != null) {
                for (int c = 2; c < row.getLastCellNum(); c++) {
                    if ("DOM".equalsIgnoreCase(texto(row.getCell(c)))) {
                        return c;
                    }
                }
            }
            return -1;
        }

        private static CellStyle comFundo(XSSFWorkbook wb, CellStyle base, XSSFCellStyle origemDaCor) {
            XSSFCellStyle s = wb.createCellStyle();
            s.cloneStyleFrom(base);
            s.setFillForegroundColor(origemDaCor.getFillForegroundColorColor());
            s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            return s;
        }

        private static XSSFColor cor(String hex) {
            int v = Integer.parseInt(hex, 16);
            return new XSSFColor(new byte[] {(byte) (v >> 16), (byte) (v >> 8), (byte) v}, null);
        }
    }
}
