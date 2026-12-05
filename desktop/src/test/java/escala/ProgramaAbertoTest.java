package escala;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javax.imageio.ImageIO;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * Abre o programa de verdade (precisa de tela; aqui roda com Xvfb) e confere a página, a
 * ponte com o Java, a planilha gerada pelo botão de imprimir e se os dados ficam salvos
 * entre uma abertura e outra. Só roda quando pedido:
 *
 * <pre>
 *   xvfb-run mvn test -Dtest=ProgramaAbertoTest -Dprograma.saida=pasta -Dprograma.etapa=1
 *   xvfb-run mvn test -Dtest=ProgramaAbertoTest -Dprograma.saida=pasta -Dprograma.etapa=2
 * </pre>
 *
 * A etapa 1 tira as capturas de tela, gera a planilha e cadastra uma pessoa. A etapa 2 abre
 * o programa de novo, com a mesma pasta de dados, e confere se a pessoa continua lá.
 */
@EnabledIfSystemProperty(named = "programa.saida", matches = ".+")
class ProgramaAbertoTest {

    @Test
    void abreOProgramaEImprime() throws Exception {
        Path saida = Path.of(System.getProperty("programa.saida")).toAbsolutePath();
        String etapa = System.getProperty("programa.etapa", "1");
        Files.createDirectories(saida);
        System.setProperty("escala.dados", saida.resolve("dados").toString());

        CountDownLatch iniciou = new CountDownLatch(1);
        Platform.startup(iniciou::countDown);
        iniciou.await();
        Aplicativo app = new Aplicativo();
        noFx(() -> {
            try {
                app.start(new Stage());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            return null;
        });
        esperar(sem(() -> Boolean.TRUE.equals(js(app, "!!window.javaApp && !!document.getElementById('tb').rows.length"))),
                "a página carregar e a ponte com o Java ligar");

        if (etapa.equals("2")) {
            Object nomes = js(app, "S.emps.map(e=>e.nome).join('|')");
            System.out.println("Funcionários ao reabrir: " + js(app, "S.emps.length"));
            fotografar(app, saida.resolve("5-reaberto.png"));
            assertTrue(String.valueOf(nomes).contains("Zélia Persistida"),
                    "o funcionário cadastrado na etapa 1 continua lá depois de fechar e abrir");
            return;
        }

        System.out.println("Campo de data é um calendário? tipo=" + js(app,
                "(function(){var i=document.createElement('input');i.type='date';return i.type})()"));
        // Sem calendário, as datas aparecem como dd/mm/aaaa e o código da página continua vendo aaaa-mm-dd.
        Object ferias = js(app, "(function(){var P=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value');"
                + "var l=[].slice.call(document.querySelectorAll('#te input[type=date]')).filter(function(i){return P.get.call(i)});"
                + "return l.length?P.get.call(l[0])+' -> '+l[0].value:''})()");
        System.out.println("Data de férias na tela -> como a página lê: " + ferias);
        assertTrue(String.valueOf(ferias).matches("\\d{2}/\\d{2}/\\d{4} -> \\d{4}-\\d{2}-\\d{2}"));
        assertEquals("dd/mm/aaaa", js(app, "$('ad').placeholder"));
        System.out.println("Botão de imprimir: " + js(app,
                "document.querySelector('button[onclick=\"baixar()\"]').textContent"));

        String[][] abas = {{"esc", "1-escala"}, {"fun", "2-funcionarios"}, {"hor", "3-horarios"}, {"nec", "4-quantos-preciso"}};
        for (String[] aba : abas) {
            js(app, "document.querySelector('nav button[data-t=" + aba[0] + "]').click();window.scrollTo(0,0)");
            Thread.sleep(800);
            fotografar(app, saida.resolve(aba[1] + ".png"));
        }
        js(app, "document.querySelector('nav button[data-t=esc]').click()");

        // Botão de imprimir: em vez da janela de salvar, grava direto na pasta de saída.
        List<String> avisos = new ArrayList<>();
        CompletableFuture<File> aberto = new CompletableFuture<>();
        Path planilha = saida.resolve("escala-gerada.xlsx");
        noFx(() -> {
            Ponte p = app.ponte();
            p.escolherArquivo = nome -> {
                System.out.println("Nome sugerido para a planilha: " + nome);
                return planilha.toFile();
            };
            p.abrirArquivo = aberto::complete;
            p.avisar = avisos::add;
            return null;
        });
        js(app, "baixar()");
        File gerado = aberto.get(30, TimeUnit.SECONDS);
        assertEquals(List.of(), avisos);
        try (XSSFWorkbook wb = new XSSFWorkbook(Files.newInputStream(gerado.toPath()))) {
            List<String> nomes = new ArrayList<>();
            wb.forEach(s -> nomes.add(s.getSheetName()));
            System.out.println("Abas da planilha gerada: " + nomes);
            assertEquals("COMO USAR", nomes.get(0));
            assertEquals("RESUMO", nomes.get(nomes.size() - 1));
            assertEquals(js(app, "S.emps.length") + " no total",
                    wb.getSheet("COMO USAR").getRow(9).getCell(2).getStringCellValue());
        }

        // Cadastra alguém pela tela, para a etapa 2 conferir se ficou salvo.
        js(app, "document.querySelector('nav button[data-t=fun]').click();"
                + "$('nm').value='Zélia Persistida';$('ad').value='2025-03-10';$('st').value='Padaria';"
                + "if(document.querySelector('#ad').getAttribute('data-dt')&&Object.getOwnPropertyDescriptor("
                + "HTMLInputElement.prototype,'value').get.call($('ad'))!=='10/03/2025')throw 'data mal convertida';add()");
        System.out.println("Funcionários depois de cadastrar: " + js(app, "S.emps.length"));
        assertEquals("2025-03-10", js(app, "S.emps.find(e=>e.nome==='Zélia Persistida').adm"),
                "admissão digitada como 10/03/2025");
        String salvo = Files.readString(saida.resolve("dados").resolve(Pastas.DADOS));
        assertTrue(salvo.contains("Zélia Persistida"), "gravado em escala-dados.json na hora");
        noFx(() -> {
            app.web().getEngine().load("about:blank");
            return null;
        });
        Thread.sleep(500);
    }

    private static Object js(Aplicativo app, String codigo) throws Exception {
        return noFx(() -> app.web().getEngine().executeScript(codigo));
    }

    private static void fotografar(Aplicativo app, Path arquivo) throws Exception {
        WritableImage img = noFx(() -> app.web().snapshot(null, null));
        int w = (int) img.getWidth();
        int h = (int) img.getHeight();
        BufferedImage b = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        PixelReader px = img.getPixelReader();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                b.setRGB(x, y, px.getArgb(x, y));
            }
        }
        ImageIO.write(b, "png", arquivo.toFile());
        System.out.println("Captura: " + arquivo);
    }

    private static <T> T noFx(Supplier<T> tarefa) throws Exception {
        CompletableFuture<T> f = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                f.complete(tarefa.get());
            } catch (Throwable t) {
                f.completeExceptionally(t);
            }
        });
        return f.get(30, TimeUnit.SECONDS);
    }

    private static void esperar(Supplier<Boolean> condicao, String oQue) throws Exception {
        long fim = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < fim) {
            try {
                if (condicao.get()) {
                    return;
                }
            } catch (RuntimeException ignorado) {
                // a página ainda não terminou de carregar
            }
            Thread.sleep(200);
        }
        throw new AssertionError("Demorou demais para " + oQue);
    }

    @FunctionalInterface
    private interface ComExcecao<T> {
        T get() throws Exception;
    }

    private static <T> Supplier<T> sem(ComExcecao<T> c) {
        return () -> {
            try {
                return c.get();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        };
    }
}
