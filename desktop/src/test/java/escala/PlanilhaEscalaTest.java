package escala;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlanilhaEscalaTest {

    static final LocalDate INICIO = LocalDate.of(2026, 12, 21);

    @Test
    void oModeloEmbutidoEhAPlanilhaDaRaizDoRepositorio() throws Exception {
        byte[] raiz = Files.readAllBytes(Path.of("..", "Escala de folgas 5x2.xlsx"));
        try (InputStream in = PlanilhaEscala.abrirModelo()) {
            assertArrayEquals(raiz, in.readAllBytes());
        }
        assertNull(PlanilhaEscala.class.getResource("/escala/app/templates"),
                "a pasta templates/ não deve entrar no programa");
    }

    @Test
    void preencheAsAbasDosSetoresNoLayoutDoModelo() throws Exception {
        try (XSSFWorkbook wb = gerar(exemplo(42, 2))) {
            List<String> abas = new ArrayList<>();
            wb.forEach(s -> abas.add(s.getSheetName()));
            assertEquals(List.of("COMO USAR", "Açougue", "Caixa", "Frios", "RESUMO"), abas,
                    "só os setores da escala, na ordem, e Frios criado a partir do modelo");

            XSSFSheet a = wb.getSheet("Açougue");
            assertEquals("ESCALA DE FOLGAS 5x2 — AÇOUGUE", texto(a, 0, 0));
            assertTrue(texto(a, 1, 0).startsWith("21/12/2026 a 31/01/2027   ·   X = folga"));
            assertTrue(texto(a, 1, 0).endsWith("manhã 06:30 às 15:54   ·   tarde 11:36 às 21:00"));
            assertEquals("Nº", texto(a, 3, 0));
            assertEquals("FUNCIONÁRIO", texto(a, 3, 1));
            assertEquals("21/12", texto(a, 3, 2));
            assertEquals("31/01", texto(a, 3, 43), "42 dias, da coluna C à AR");
            assertNull(cel(a, 3, 44));
            assertEquals("SEG", texto(a, 4, 2));
            assertEquals("DOM", texto(a, 4, 8));
            assertEquals("DOM", texto(a, 4, 43));

            assertEquals("TURNO DA MANHÃ  ·  06:30 às 15:54  ·  1 h de intervalo", texto(a, 5, 0));
            assertTrue(a.getMergedRegions().contains(CellRangeAddress.valueOf("A1:AR1")));
            assertTrue(a.getMergedRegions().contains(CellRangeAddress.valueOf("A6:AR6")));
            assertEquals(1.0, cel(a, 6, 0).getNumericCellValue());
            assertEquals("Ana Lima", texto(a, 6, 1));
            assertEquals("Bruno Costa", texto(a, 7, 1));
            assertEquals("X", texto(a, 6, 2), "folga no 1º dia");
            assertEquals("", texto(a, 6, 3), "trabalho fica em branco");
            assertEquals("FÉR", texto(a, 7, 9));

            Cell soma = cel(a, 8, 2);
            assertEquals("Trabalhando no dia (mínimo 1)", texto(a, 8, 1));
            assertEquals(CellType.FORMULA, soma.getCellType());
            assertEquals("2-COUNTA(C7:C8)", soma.getCellFormula());
            assertEquals(1.0, soma.getNumericCellValue(), "valor já calculado na planilha");

            assertEquals("TURNO DA TARDE  ·  11:36 às 21:00  ·  1 h de intervalo", texto(a, 10, 0));
            assertEquals("Carla Dias", texto(a, 11, 1));
            assertEquals("3-COUNTA(C12:C14)", cel(a, 14, 2).getCellFormula());
            assertEquals(2, a.getSheetConditionalFormatting().getNumConditionalFormattings(),
                    "a linha de soma de cada turno fica vermelha abaixo do mínimo");
            assertEquals(CellRangeAddress.valueOf("C15:AR15"),
                    a.getSheetConditionalFormatting().getConditionalFormattingAt(1).getFormattingRanges()[0]);
            assertNull(a.getRow(16), "nada sobra do exemplo do modelo");

            assertEquals("D7E8DC", fundo(a, 6, 2), "folga em verde, como no modelo");
            assertEquals("CFE0F5", fundo(a, 7, 9), "férias em azul");
            assertEquals("FFF6D1", fundo(a, 7, 8), "domingo de trabalho em amarelo");
            assertEquals(a.getColumnWidth(2), a.getColumnWidth(43));
            assertEquals(CellRangeAddress.valueOf("1:5").formatAsString(), a.getRepeatingRows().formatAsString());
            assertEquals(CellRangeAddress.valueOf("A:B").formatAsString(), a.getRepeatingColumns().formatAsString());
            assertTrue(a.getPrintSetup().getLandscape());

            XSSFSheet f = wb.getSheet("Frios");
            assertEquals("ESCALA DE FOLGAS 5x2 — FRIOS", texto(f, 0, 0));
            assertEquals("Edu Rocha", texto(f, 6, 1));
        }
    }

    @Test
    void atualizaComoUsarEResumoComOsHorariosDaEscala() throws Exception {
        try (XSSFWorkbook wb = gerar(exemplo(35, 3))) {
            XSSFSheet c = wb.getSheet("COMO USAR");
            assertEquals("21/12/2026 a 24/01/2027", texto(c, 2, 1));
            assertEquals("Açougue  ·  Caixa  ·  Frios", texto(c, 5, 2));
            assertEquals("42 h por semana · 8h24 por dia · 5 dias de trabalho, 2 de folga", texto(c, 6, 2));
            assertEquals("Turno da manhã", texto(c, 7, 1));
            assertEquals("06:30 às 15:54 com 1 h de intervalo", texto(c, 7, 2));
            assertEquals("Turno da tarde", texto(c, 8, 1));
            assertEquals("Turno Intermediário", texto(c, 9, 1), "um horário a mais empurra as linhas");
            assertEquals("09:00 às 15:00 com 30 min de intervalo", texto(c, 9, 2));
            assertEquals("Funcionários", texto(c, 10, 1));
            assertEquals("7 no total", texto(c, 10, 2));
            assertEquals("Atenção", texto(c, 29, 1));
            assertEquals("'COMO USAR'!$A$1:$C$30", wb.getPrintArea(0));

            XSSFSheet r = wb.getSheet("RESUMO");
            assertEquals(List.of("SETOR", "PESSOAS", "MANHÃ", "TARDE", "INTERMEDIÁRIO",
                    "MÍN. POR TURNO", "HOMENS / MULHERES", "SITUAÇÃO"), linha(r, 3));
            assertEquals(List.of("Açougue", "5", "2", "3", "0", "Manhã 1 · Tarde 2", "3 / 2",
                    "Faltam 2 colaboradores (Tarde 2)"), linha(r, 4));
            assertEquals(List.of("Caixa", "1", "0", "1", "0", "2", "1 / 0",
                    "Falta 1 colaborador (Tarde 1)"), linha(r, 5));
            assertEquals("Quadro completo", texto(r, 6, 7));
            assertNull(r.getRow(7));
            assertEquals("F4F7F4", fundo(r, 4, 0), "linhas alternadas como no modelo");
            assertNull(fundo(r, 5, 0));
        }
    }

    @Test
    void entendeOJsonQueAPaginaEnvia() {
        DadosEscala d = DadosEscala.deJson(new Gson().toJson(exemplo(35, 2)));
        assertEquals(390, d.horarios().get(0).ini());
        assertEquals(630, d.horarios().get(0).intervalo(), "o campo 'int' da página");
        assertEquals('F', d.setores().get(0).blocos().get(0).funcionarios().get(0).dia(0));
        assertThrows(IllegalArgumentException.class, () -> DadosEscala.deJson("{}"));
    }

    @Test
    void gravaOArquivoNoDestino(@TempDir Path pasta) throws Exception {
        Path destino = pasta.resolve("escala.xlsx");
        Ponte.gravar(DadosEscala.deJson(new Gson().toJson(exemplo(56, 2))), destino);
        try (XSSFWorkbook wb = new XSSFWorkbook(Files.newInputStream(destino))) {
            assertEquals("14/02", texto(wb.getSheet("Açougue"), 3, 57), "56 dias");
        }
        try (var arquivos = Files.list(pasta)) {
            assertEquals(1, arquivos.count(), "sem arquivo temporário sobrando");
        }
    }

    // ------------------------------------------------------------------ apoio

    static XSSFWorkbook gerar(Map<String, Object> dados) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PlanilhaEscala.gerar(DadosEscala.deJson(new Gson().toJson(dados)), out);
        return new XSSFWorkbook(new ByteArrayInputStream(out.toByteArray()));
    }

    /** Escala de exemplo no mesmo formato que o index.html envia. */
    static Map<String, Object> exemplo(int dias, int horarios) {
        List<String> datas = new ArrayList<>();
        for (int i = 0; i < dias; i++) {
            datas.add(INICIO.plusDays(i).toString());
        }
        List<Map<String, Object>> hs = new ArrayList<>(List.of(
                horario("M", "Manhã", 390, 630, 60, 954),
                horario("T", "Tarde", 696, 936, 60, 1260)));
        if (horarios > 2) {
            hs.add(horario("h1", "Intermediário", 540, 720, 30, 900));
        }
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("dias", datas);
        d.put("fase", 42);
        d.put("domf", 4);
        d.put("horarios", hs);
        d.put("setores", List.of(
                setor("Açougue",
                        bloco("M", 1, 2, pessoa("Ana Lima", "F", "FW", dias), pessoa("Bruno Costa", "H", "WWWWWWWV", dias)),
                        bloco("T", 2, 5, pessoa("Carla Dias", "F", "W", dias), pessoa("Davi Melo", "H", "W", dias),
                                pessoa("Elias Reis", "H", "W", dias)),
                        bloco("h1", 0, 0)),
                setor("Caixa", bloco("M", 2, 0), bloco("T", 2, 2, pessoa("Fábio Luz", "H", "W", dias)), bloco("h1", 0, 0)),
                setor("Frios", bloco("M", 1, 1, pessoa("Edu Rocha", "H", "W", dias)), bloco("T", 0, 0), bloco("h1", 0, 0))));
        return d;
    }

    static Map<String, Object> horario(String id, String nome, int ini, int intervalo, int pausa, int fim) {
        return Map.of("id", id, "nome", nome, "ini", ini, "int", intervalo, "pausa", pausa, "fim", fim);
    }

    static Map<String, Object> setor(String nome, Map<?, ?>... blocos) {
        return Map.of("nome", nome, "blocos", List.of(blocos));
    }

    static Map<String, Object> bloco(String horario, int minimo, int preciso, Map<?, ?>... pessoas) {
        return Map.of("horario", horario, "minimo", minimo, "preciso", preciso, "funcionarios", List.of(pessoas));
    }

    /** O padrão se repete até completar os dias. */
    static Map<String, Object> pessoa(String nome, String sexo, String padrao, int dias) {
        return Map.of("nome", nome, "sexo", sexo, "dias", padrao.repeat(dias).substring(0, dias));
    }

    static Cell cel(XSSFSheet s, int r, int c) {
        Row row = s.getRow(r);
        return row == null ? null : row.getCell(c);
    }

    static String texto(XSSFSheet s, int r, int c) {
        Cell x = cel(s, r, c);
        if (x == null) {
            return "";
        }
        return switch (x.getCellType()) {
            case STRING -> x.getStringCellValue();
            case NUMERIC -> String.valueOf((int) x.getNumericCellValue());
            default -> "";
        };
    }

    static List<String> linha(XSSFSheet s, int r) {
        List<String> v = new ArrayList<>();
        for (int c = 0; c < s.getRow(r).getLastCellNum(); c++) {
            v.add(texto(s, r, c));
        }
        return v;
    }

    static String fundo(XSSFSheet s, int r, int c) {
        XSSFCellStyle st = (XSSFCellStyle) cel(s, r, c).getCellStyle();
        if (st.getFillForegroundColorColor() == null || st.getFillForegroundColorColor().getRGB() == null) {
            return null;
        }
        byte[] rgb = st.getFillForegroundColorColor().getRGB();
        return String.format("%02X%02X%02X", rgb[0], rgb[1], rgb[2]);
    }
}
