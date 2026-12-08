package escala;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class AtualizacaoTest {
    private static final Atualizacao.Resultado EM_DIA = Atualizacao.Resultado.EM_DIA;
    private static final Atualizacao.Resultado SEM_RESPOSTA = Atualizacao.Resultado.SEM_RESPOSTA;
    private static final String DOWNLOADS = "https://github.com/exemplo/escala/releases/latest";

    @Test
    void comparaVersoesNumeroANumero() {
        assertTrue(Atualizacao.comparar("1.10.0", "1.9.2") > 0);
        assertTrue(Atualizacao.comparar("1.1.0", "1.1.1") < 0);
        assertEquals(0, Atualizacao.comparar("1.2", "1.2.0"));
        assertEquals(0, Atualizacao.comparar("v1.2.0", "1.2.0"));
        assertTrue(Atualizacao.comparar("2.0.0", "1.99.99") > 0);
    }

    @Test
    void entendeAUltimaReleaseDoGitHub() {
        String json = "{\"tag_name\":\"v1.2.0\",\"html_url\":\"https://github.com/exemplo/escala/releases/tag/v1.2.0\","
                + "\"assets\":[{\"name\":\"x.exe\"}]}";
        assertEquals(nova("1.2.0", "https://github.com/exemplo/escala/releases/tag/v1.2.0"),
                Atualizacao.interpretar(json, "1.1.0", DOWNLOADS));
    }

    @Test
    void entendeUmJsonSimples() {
        assertEquals(nova("1.3.0", "https://exemplo.com.br/escala"),
                Atualizacao.interpretar("{\"versao\":\"1.3.0\",\"pagina\":\"https://exemplo.com.br/escala\"}", "1.1.0", DOWNLOADS));
        assertEquals(nova("1.3.0", DOWNLOADS),
                Atualizacao.interpretar("{\"versao\":\"1.3.0\"}", "1.1.0", DOWNLOADS), "sem página, usa a padrão");
    }

    @Test
    void naoAvisaQuandoNaoHaVersaoNova() {
        assertEquals(EM_DIA, Atualizacao.interpretar("{\"tag_name\":\"v1.1.0\"}", "1.1.0", DOWNLOADS));
        assertEquals(EM_DIA, Atualizacao.interpretar("{\"tag_name\":\"v1.0.9\"}", "1.1.0", DOWNLOADS));
    }

    @Test
    void ignoraRespostasEstranhas() {
        for (String json : new String[] {"", "lixo", "[]", "{}", "{\"tag_name\":\"nova\"}", "{\"tag_name\":{\"a\":1}}",
                "{\"message\":\"Not Found\"}"}) {
            assertEquals(SEM_RESPOSTA, Atualizacao.interpretar(json, "1.1.0", DOWNLOADS), json);
        }
    }

    @Test
    void soAbrePaginasDaInternet() {
        assertEquals(DOWNLOADS, Atualizacao.interpretar(
                "{\"versao\":\"9.0\",\"pagina\":\"file:///C:/Windows/System32/calc.exe\"}", "1.1.0", DOWNLOADS)
                .nova().pagina());
    }

    @Test
    void consultaOEnderecoENuncaFalha() throws Exception {
        HttpServer s = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        responder(s, "/nova", 200, "{\"tag_name\":\"v2.0.0\",\"html_url\":\"https://exemplo.com.br/v2\"}");
        responder(s, "/igual", 200, "{\"tag_name\":\"v1.1.0\"}");
        responder(s, "/privado", 404, "{\"message\":\"Not Found\"}");
        responder(s, "/lixo", 200, "<html>erro</html>");
        s.start();
        try {
            String base = "http://127.0.0.1:" + s.getAddress().getPort();
            Duration d = Duration.ofSeconds(5);
            assertEquals(nova("2.0.0", "https://exemplo.com.br/v2"),
                    Atualizacao.verificar(versao(base + "/nova"), d));
            assertEquals(EM_DIA, Atualizacao.verificar(versao(base + "/igual"), d));
            assertEquals(SEM_RESPOSTA, Atualizacao.verificar(versao(base + "/privado"), d));
            assertEquals(SEM_RESPOSTA, Atualizacao.verificar(versao(base + "/lixo"), d));
        } finally {
            s.stop(0);
        }
        assertEquals(SEM_RESPOSTA, Atualizacao.verificar(versao("http://127.0.0.1:9/x"), Duration.ofSeconds(2)));
    }

    @Test
    void aVersaoDoProgramaVemDoPom() {
        Versao v = Versao.doPrograma();
        assertTrue(v.atual().matches("\\d+\\.\\d+\\.\\d+"), v.atual());
        assertTrue(v.verificacao().toString().startsWith("https://api.github.com/repos/")
                || System.getProperty("escala.atualizacao.url") != null, v.verificacao().toString());
        assertTrue(v.downloads().startsWith("https://github.com/"), v.downloads());
    }

    private static Atualizacao.Resultado nova(String versao, String pagina) {
        return new Atualizacao.Resultado(Atualizacao.Situacao.NOVA, new Atualizacao.Nova(versao, pagina));
    }

    private static Versao versao(String url) {
        return new Versao("1.1.0", URI.create(url), DOWNLOADS);
    }

    private static void responder(HttpServer s, String caminho, int codigo, String corpo) {
        s.createContext(caminho, troca -> {
            byte[] b = corpo.getBytes(StandardCharsets.UTF_8);
            troca.sendResponseHeaders(codigo, b.length);
            troca.getResponseBody().write(b);
            troca.close();
        });
    }
}
