package escala;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PastasTest {

    @Test
    void osDadosSalvosEntramNaPaginaAntesDoCodigoDela(@TempDir Path pasta) throws Exception {
        Pastas.salvarDados(pasta, "{\"emps\":[{\"nome\":\"Ana </script><b>\"}]}");
        String html = Files.readString(Pastas.pagina(pasta));
        int dados = html.indexOf("window.__dadosJava=");
        assertTrue(dados > 0 && dados < html.indexOf("</head>"));
        assertFalse(html.substring(dados, html.indexOf("</head>")).contains("</script><b>"),
                "o nome não pode fechar a tag script");
        assertTrue(html.contains("javaApp.exportar"), "é o index.html da raiz, com a ponte para imprimir");
    }

    @Test
    void semDadosSalvosAPaginaVaiComoEsta(@TempDir Path pasta) throws Exception {
        assertFalse(Files.readString(Pastas.pagina(pasta)).contains("__dadosJava="));
    }

    @Test
    void arquivoEstragadoEhGuardadoAParteENaoSobrescrito(@TempDir Path pasta) throws Exception {
        Files.writeString(pasta.resolve(Pastas.DADOS), "{\"emps\":[");
        assertNull(Pastas.lerDados(pasta));
        assertFalse(Files.exists(pasta.resolve(Pastas.DADOS)));
        try (var l = Files.list(pasta)) {
            assertEquals(1, l.filter(p -> p.getFileName().toString().startsWith("escala-dados.com-erro-")).count());
        }
    }

    @Test
    void naoGravaTextoQueNaoSejaJson(@TempDir Path pasta) throws Exception {
        Pastas.salvarDados(pasta, "{\"a\":1}");
        assertThrows(RuntimeException.class, () -> Pastas.salvarDados(pasta, "lixo"));
        assertEquals("{\"a\":1}", Pastas.lerDados(pasta));
        assertTrue(Files.exists(pasta.resolve("escala-dados.copia.json")));
    }
}
