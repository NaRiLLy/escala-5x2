package escala;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.LocalDate;
import java.util.List;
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
    void aPaginaNaoTemMaisOsFuncionariosDeTeste(@TempDir Path pasta) throws Exception {
        String html = Files.readString(Pastas.pagina(pasta));
        assertFalse(html.contains("demo()"), "sem o botão que carregava 50 funcionários de teste");
        assertFalse(html.contains("Carregar 50"));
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
        assertThrows(RuntimeException.class, () -> Pastas.salvarDados(pasta, "[1,2]"));
        assertEquals("{\"a\":1}", Pastas.lerDados(pasta));
    }

    @Test
    void guardaUmaCopiaPorDiaComOQueHaviaAntes(@TempDir Path pasta) throws Exception {
        Pastas.salvarDados(pasta, "{\"emps\":[],\"v\":1}");
        assertFalse(Files.exists(pasta.resolve(Pastas.COPIAS)), "na primeira gravação não há o que copiar");
        Pastas.salvarDados(pasta, "{\"emps\":[],\"v\":2}");
        Pastas.salvarDados(pasta, "{\"emps\":[],\"v\":3}");
        Path doDia = pasta.resolve(Pastas.COPIAS).resolve("escala-dados-" + LocalDate.now() + ".json");
        assertEquals("{\"emps\":[],\"v\":1}", Files.readString(doDia), "a cópia do dia é o que havia no começo do dia");
        assertEquals(List.of(doDia), copias(pasta));
        assertEquals("{\"emps\":[],\"v\":3}", Pastas.lerDados(pasta));
    }

    @Test
    void mantemSoAsCopiasMaisRecentes(@TempDir Path pasta) throws Exception {
        Path dir = Files.createDirectories(pasta.resolve(Pastas.COPIAS));
        long agora = System.currentTimeMillis();
        for (int i = 0; i < Pastas.COPIAS_GUARDADAS + 5; i++) {
            Path p = dir.resolve("escala-dados-velha-" + i + ".json");
            Files.writeString(p, "{}");
            Files.setLastModifiedTime(p, FileTime.fromMillis(agora - (i + 1) * 86_400_000L));
        }
        Files.writeString(dir.resolve("anotacoes.txt"), "não é cópia");
        Pastas.limparCopias(pasta);
        List<Path> ficaram = copias(pasta);
        assertEquals(Pastas.COPIAS_GUARDADAS, ficaram.size());
        assertTrue(ficaram.contains(dir.resolve("escala-dados-velha-0.json")), "a mais nova fica");
        assertFalse(ficaram.contains(dir.resolve("escala-dados-velha-" + (Pastas.COPIAS_GUARDADAS + 4) + ".json")),
                "a mais velha sai");
        assertTrue(Files.exists(dir.resolve("anotacoes.txt")), "só mexe nas cópias");
    }

    @Test
    void copiaDeSegurancaLevaOMotivoNoNome(@TempDir Path pasta) throws Exception {
        assertNull(Pastas.copiaDeSeguranca(pasta, "antes-de-remover-todos"), "sem dados, nada a copiar");
        Pastas.salvarDados(pasta, "{\"emps\":[{\"nome\":\"Ana\"}]}");
        Path c = Pastas.copiaDeSeguranca(pasta, "Antes de remover TODOS!/../x");
        assertTrue(c.getFileName().toString().matches("escala-dados-\\d{4}-\\d{2}-\\d{2}-\\d{6}-antesderemovertodosx\\.json"),
                c.getFileName().toString());
        assertEquals(pasta.resolve(Pastas.COPIAS), c.getParent(), "o motivo não escolhe a pasta");
        assertEquals("{\"emps\":[{\"nome\":\"Ana\"}]}", Files.readString(c));
    }

    @Test
    void restaurarTrocaOsDadosEGuardaOsAnteriores(@TempDir Path pasta, @TempDir Path pendrive) throws Exception {
        Pastas.salvarDados(pasta, "{\"emps\":[{\"nome\":\"Atual\"}]}");
        Path copia = pendrive.resolve("copia.json");
        Files.writeString(copia, "{\"emps\":[{\"nome\":\"Ana\"},{\"nome\":\"Bia\"}],\"fase\":44}");
        assertEquals(2, Pastas.restaurar(pasta, copia));
        assertEquals(Files.readString(copia), Pastas.lerDados(pasta));
        assertTrue(copias(pasta).stream().anyMatch(p -> p.getFileName().toString().endsWith("-antes-de-restaurar.json")));
        String antes = Files.readString(copias(pasta).stream()
                .filter(p -> p.getFileName().toString().endsWith("-antes-de-restaurar.json")).findFirst().orElseThrow());
        assertTrue(antes.contains("Atual"));
    }

    @Test
    void naoRestauraArquivoQueNaoSejaCopia(@TempDir Path pasta, @TempDir Path outro) throws Exception {
        Pastas.salvarDados(pasta, "{\"emps\":[{\"nome\":\"Atual\"}]}");
        for (String conteudo : new String[] {"lixo", "{\"a\":1}", "{\"emps\":3}", "[]"}) {
            Path p = outro.resolve("x.json");
            Files.writeString(p, conteudo);
            assertThrows(IllegalArgumentException.class, () -> Pastas.restaurar(pasta, p), conteudo);
        }
        assertEquals("{\"emps\":[{\"nome\":\"Atual\"}]}", Pastas.lerDados(pasta), "os dados atuais ficam intactos");
    }

    private static List<Path> copias(Path pasta) throws Exception {
        Path dir = pasta.resolve(Pastas.COPIAS);
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (var l = Files.list(dir)) {
            return l.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
    }
}
