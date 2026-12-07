package escala;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javafx.application.Platform;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javax.imageio.ImageIO;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * Abre o programa de verdade (precisa de tela; aqui roda com Xvfb) como quem vai usar pela
 * primeira vez, e depois reabre para ver se os dados ficaram. Só roda quando pedido:
 *
 * <pre>
 *   xvfb-run mvn test -Dtest=ProgramaAbertoTest -Dprograma.saida=pasta -Dprograma.etapa=1
 *   xvfb-run mvn test -Dtest=ProgramaAbertoTest -Dprograma.saida=pasta -Dprograma.etapa=2
 * </pre>
 *
 * Um servidor local faz o papel do GitHub: na etapa 1 ele anuncia uma versão nova, na etapa 2
 * a mesma versão do programa.
 *
 * <p>Etapa 1: o programa abre vazio, com as instruções e o aviso de versão nova; cadastra
 * funcionários pela tela, tira as capturas, gera a planilha, testa as confirmações e salva uma
 * cópia de segurança "num pen drive". Etapa 2: reabre, confere que os dados continuam lá,
 * remove todos (o programa guarda uma cópia antes) e restaura a cópia do pen drive.
 */
@EnabledIfSystemProperty(named = "programa.saida", matches = ".+")
class ProgramaAbertoTest {

    /** Nome, setor e sexo de quem é cadastrado pela tela na etapa 1. */
    private static final String[][] EQUIPE = {
        {"Ana Souza", "Caixa", "F"}, {"Bruno Lima", "Caixa", "H"}, {"Carla Dias", "Caixa", "F"},
        {"Diego Alves", "Açougue", "H"}, {"Edson Rocha", "Açougue", "H"}, {"Fábio Melo", "Açougue", "H"},
        {"Gisele Prado", "Padaria", "F"}, {"Hugo Torres", "Padaria", "H"}, {"Íris Campos", "Padaria", "F"},
        {"João Pires", "Hortifrúti", "H"}, {"Kátia Reis", "Hortifrúti", "F"}, {"Luana Costa", "Hortifrúti", "F"},
        {"Márcio Nunes", "Balconista", "H"}, {"Nair Gomes", "Balconista", "F"}, {"Otávio Cruz", "Balconista", "H"},
        {"Paula Freitas", "Reposição", "F"}, {"Renato Silva", "Reposição", "H"}, {"Sônia Ramos", "Reposição", "F"},
        {"Tiago Moura", "Limpeza", "H"}, {"Vera Lúcia", "Limpeza", "F"}, {"Wagner Leal", "Limpeza", "H"},
    };

    private final List<String> avisos = new CopyOnWriteArrayList<>();
    private final List<String> perguntas = new CopyOnWriteArrayList<>();
    private final AtomicBoolean responderSim = new AtomicBoolean(true);
    private final CompletableFuture<URI> abriuEndereco = new CompletableFuture<>();

    @Test
    void abreOProgramaComoQuemVaiUsar() throws Exception {
        Path saida = Path.of(System.getProperty("programa.saida")).toAbsolutePath();
        String etapa = System.getProperty("programa.etapa", "1");
        Path dados = saida.resolve("dados");
        Files.createDirectories(saida);
        System.setProperty("escala.dados", dados.toString());

        String atual = Versao.doPrograma().atual();
        String oferecida = etapa.equals("1") ? "9.9.0" : atual;
        CountDownLatch consultou = new CountDownLatch(1);
        HttpServer github = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        github.createContext("/releases/latest", troca -> {
            byte[] b = ("{\"tag_name\":\"v" + oferecida + "\",\"html_url\":"
                    + "\"https://github.com/exemplo/escala/releases/tag/v" + oferecida + "\"}").getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(200, b.length);
            troca.getResponseBody().write(b);
            troca.close();
            consultou.countDown();
        });
        github.start();
        System.setProperty("escala.atualizacao.url",
                "http://127.0.0.1:" + github.getAddress().getPort() + "/releases/latest");

        try {
            CountDownLatch iniciou = new CountDownLatch(1);
            Platform.startup(iniciou::countDown);
            iniciou.await();
            Aplicativo app = new Aplicativo();
            Stage janela = noFx(() -> {
                Stage st = new Stage();
                try {
                    app.start(st);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                // A página ainda não carregou: dá tempo de trocar as janelas do sistema por respostas do teste.
                app.web().getEngine().setConfirmHandler(pergunta -> {
                    perguntas.add(pergunta);
                    return responderSim.get();
                });
                Ponte p = app.ponte();
                p.avisar = avisos::add;
                p.abrirEndereco = abriuEndereco::complete;
                return st;
            });
            esperar(sem(() -> Boolean.TRUE.equals(js(app, "!!window.javaApp && !document.getElementById('dados').hidden"))),
                    "a página carregar e a ponte com o Java ligar");
            String titulo = noFx(janela::getTitle);
            System.out.println("Título da janela: " + titulo);
            assertTrue(titulo.contains(atual), "a versão aparece no título");

            if (etapa.equals("2")) {
                reabrir(app, saida, dados, consultou);
            } else {
                primeiraVez(app, saida, dados, atual, consultou);
            }
            noFx(() -> {
                app.web().getEngine().load("about:blank");
                return null;
            });
            Thread.sleep(500);
        } finally {
            github.stop(0);
        }
    }

    private void primeiraVez(Aplicativo app, Path saida, Path dados, String atual, CountDownLatch consultou)
            throws Exception {
        // Abre vazio, com as instruções, e sem o botão de 50 funcionários de teste.
        assertEquals(0, numero(js(app, "S.emps.length")), "a primeira abertura começa sem ninguém");
        assertTrue(texto(js(app, "$('aud').textContent")).contains("Para montar a primeira escala"));
        assertEquals("none", js(app, "$('tabs').style.display"), "sem funcionários, a tabela vazia não aparece");
        assertEquals(Boolean.FALSE, js(app, "!!document.querySelector('[onclick*=\"demo\"]')"));
        assertFalse(texto(js(app, "document.body.textContent")).contains("50 funcionários"));

        // Aviso de versão nova, vindo do "GitHub".
        assertTrue(consultou.await(15, TimeUnit.SECONDS), "o programa procurou versão nova ao abrir");
        esperar(sem(() -> Boolean.FALSE.equals(js(app, "$('atualizacao').hidden"))), "o aviso de versão nova aparecer");
        String aviso = texto(js(app, "$('atualizacao').textContent"));
        System.out.println("Aviso de atualização: " + aviso);
        assertTrue(aviso.contains("9.9.0") && aviso.contains(atual), aviso);
        fotografar(app, saida.resolve("1-inicio.png"));

        js(app, "document.querySelector('#atualizacao button.pri').click()");
        assertEquals(URI.create("https://github.com/exemplo/escala/releases/tag/v9.9.0"),
                abriuEndereco.get(10, TimeUnit.SECONDS), "o botão abre a página da versão nova");
        js(app, "[].slice.call(document.querySelectorAll('#atualizacao button')).pop().click()");
        assertEquals(Boolean.TRUE, js(app, "$('atualizacao').hidden"), "\"Agora não\" esconde o aviso");

        js(app, "baixar()");
        assertEquals(List.of("Cadastre funcionários antes de gerar a planilha."), avisos);
        avisos.clear();

        // Cadastra a equipe pela tela, como uma pessoa faria. Um em cada cinco tem férias marcadas.
        assertEquals("dd/mm/aaaa", js(app, "$('ad').placeholder"));
        StringBuilder cadastro = new StringBuilder("irPara('fun');");
        for (int i = 0; i < EQUIPE.length; i++) {
            cadastro.append(String.format("$('nm').value='%s';$('st').value='%s';$('sx').value='%s';"
                    + "$('ad').value='%02d/%02d/2024';$('fi').value='%s';$('fd').value='%d';add();",
                    EQUIPE[i][0], EQUIPE[i][1], EQUIPE[i][2], 10 + i % 15, 1 + i % 9,
                    i % 5 == 0 ? "2027-01-04" : "", i % 5 == 0 ? 10 : 30));
        }
        js(app, cadastro + "$('fi').value='';$('fd').value='30';");
        assertEquals(EQUIPE.length, numero(js(app, "S.emps.length")));
        assertEquals("2024-01-10", js(app, "S.emps[0].adm"), "admissão digitada como 10/01/2024");

        // Sem calendário no navegador embutido, as datas aparecem como dd/mm/aaaa e a página lê aaaa-mm-dd.
        Object ferias = js(app, "(function(){var P=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value');"
                + "var l=[].slice.call(document.querySelectorAll('#te input[type=date]')).filter(function(i){return P.get.call(i)});"
                + "return l.length?P.get.call(l[0])+' -> '+l[0].value:''})()");
        System.out.println("Data de férias na tela -> como a página lê: " + ferias);
        assertTrue(texto(ferias).matches("\\d{2}/\\d{2}/\\d{4} -> \\d{4}-\\d{2}-\\d{2}"), texto(ferias));

        String[][] abas = {{"esc", "2-escala"}, {"fun", "3-funcionarios"}, {"hor", "4-horarios"}, {"nec", "5-quantos-preciso"}};
        for (String[] aba : abas) {
            js(app, "irPara('" + aba[0] + "');window.scrollTo(0,0)");
            Thread.sleep(800);
            fotografar(app, saida.resolve(aba[1] + ".png"));
        }

        // Quadro dos dados: onde ficam, quando foi salvo, versão.
        js(app, "irPara('esc');$('dados').open=true;$('dados').scrollIntoView()");
        Thread.sleep(500);
        String quadro = texto(js(app, "$('dados').textContent"));
        System.out.println("Quadro dos dados: " + quadro.replaceAll("\\s+", " ").trim());
        assertTrue(texto(js(app, "$('dsalvo').textContent")).matches("· salvo às \\d{2}:\\d{2}"));
        assertEquals(dados.toAbsolutePath().toString(), js(app, "$('dpasta').textContent"));
        assertTrue(quadro.contains("versão " + atual));
        fotografar(app, saida.resolve("6-dados.png"));
        js(app, "$('dados').open=false;window.scrollTo(0,0)");

        // Botão de imprimir: em vez da janela de salvar, grava direto na pasta de saída.
        CompletableFuture<File> aberto = new CompletableFuture<>();
        Path planilha = saida.resolve("escala-gerada.xlsx");
        noFx(() -> {
            Ponte p = app.ponte();
            p.escolherArquivo = nome -> {
                System.out.println("Nome sugerido para a planilha: " + nome);
                return planilha.toFile();
            };
            p.abrirArquivo = aberto::complete;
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
            assertEquals(EQUIPE.length + " no total", wb.getSheet("COMO USAR").getRow(9).getCell(2).getStringCellValue());
        }

        // Remover pede confirmação; "Cancelar" não remove.
        responderSim.set(false);
        js(app, "del(S.emps.find(e=>e.nome==='Ana Souza').id)");
        assertEquals("Remover Ana Souza da escala?", perguntas.get(perguntas.size() - 1));
        assertEquals(EQUIPE.length, numero(js(app, "S.emps.length")), "cancelou, ninguém saiu");
        responderSim.set(true);
        js(app, "del(S.emps.find(e=>e.nome==='Ana Souza').id)");
        assertEquals(EQUIPE.length - 1, numero(js(app, "S.emps.length")));

        // Cadastra alguém com a data digitada, para a etapa 2 conferir se ficou salvo.
        js(app, "irPara('fun');$('nm').value='Zélia Persistida';$('ad').value='10/03/2025';$('st').value='Padaria';add()");
        assertEquals("2025-03-10", js(app, "S.emps.find(e=>e.nome==='Zélia Persistida').adm"));
        String salvo = Files.readString(dados.resolve(Pastas.DADOS));
        assertTrue(salvo.contains("Zélia Persistida") && !salvo.contains("Ana Souza"), "gravado em escala-dados.json na hora");
        Path doDia = dados.resolve(Pastas.COPIAS).resolve("escala-dados-" + LocalDate.now() + ".json");
        assertTrue(Files.exists(doDia), "cópia de segurança do dia");
        System.out.println("Cópias guardadas: " + listar(dados.resolve(Pastas.COPIAS)));

        // "Salvar uma cópia em outro lugar" (um pen drive, por exemplo).
        Path pendrive = saida.resolve("copia-no-pendrive.json");
        noFx(() -> {
            app.ponte().escolherCopia = nome -> {
                System.out.println("Nome sugerido para a cópia: " + nome);
                return pendrive.toFile();
            };
            return null;
        });
        js(app, "document.querySelector('#dados button').click()");
        esperar(() -> avisos.stream().anyMatch(a -> a.startsWith("Cópia salva em")), "a cópia ser salva");
        assertEquals(salvo, Files.readString(pendrive));
        avisos.clear();
    }

    private void reabrir(Aplicativo app, Path saida, Path dados, CountDownLatch consultou) throws Exception {
        int n = numero(js(app, "S.emps.length"));
        System.out.println("Funcionários ao reabrir: " + n);
        assertTrue(texto(js(app, "S.emps.map(e=>e.nome).join('|')")).contains("Zélia Persistida"),
                "o funcionário cadastrado na etapa 1 continua lá depois de fechar e abrir");
        assertTrue(consultou.await(15, TimeUnit.SECONDS), "o programa procurou versão nova ao abrir");
        Thread.sleep(1500);
        assertEquals(Boolean.TRUE, js(app, "$('atualizacao').hidden"), "sem versão nova, sem aviso");
        fotografar(app, saida.resolve("7-reaberto.png"));

        // "Remover todos" pergunta antes e guarda uma cópia.
        js(app, "irPara('fun');removerTodos()");
        assertEquals("Remover todos os " + n + " funcionários? Antes, o programa guarda uma cópia de segurança.",
                perguntas.get(perguntas.size() - 1));
        assertEquals(0, numero(js(app, "S.emps.length")));
        assertEquals(0, JsonParser.parseString(Files.readString(dados.resolve(Pastas.DADOS)))
                .getAsJsonObject().getAsJsonArray("emps").size());
        Path antes = listar(dados.resolve(Pastas.COPIAS)).stream()
                .filter(p -> p.getFileName().toString().endsWith("-antes-de-remover-todos.json")).findFirst().orElseThrow();
        assertTrue(Files.readString(antes).contains("Zélia Persistida"));
        System.out.println("Cópias guardadas: " + listar(dados.resolve(Pastas.COPIAS)));

        // "Restaurar uma cópia": volta a cópia do pen drive e a página recarrega.
        Path pendrive = saida.resolve("copia-no-pendrive.json");
        noFx(() -> {
            app.ponte().escolherRestauracao = pendrive::toFile;
            return null;
        });
        js(app, "irPara('esc');[].slice.call(document.querySelectorAll('#dados button'))[1].click()");
        esperar(() -> avisos.stream().anyMatch(a -> a.startsWith("Cópia restaurada: " + n + " funcionário")),
                "a cópia ser restaurada");
        esperar(sem(() -> Boolean.TRUE.equals(js(app, "!!window.javaApp && !$('dados').hidden && S.emps.length===" + n))),
                "a página recarregar com os dados da cópia");
        assertTrue(listar(dados.resolve(Pastas.COPIAS)).stream()
                .anyMatch(p -> p.getFileName().toString().endsWith("-antes-de-restaurar.json")));
        fotografar(app, saida.resolve("8-restaurado.png"));
    }

    private static List<Path> listar(Path dir) throws Exception {
        try (Stream<Path> l = Files.list(dir)) {
            return l.sorted().toList();
        }
    }

    private static int numero(Object o) {
        return ((Number) o).intValue();
    }

    private static String texto(Object o) {
        return String.valueOf(o);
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
