package escala;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Onde o programa guarda a página e os dados do usuário. */
final class Pastas {

    static final String PAGINA = "/escala/app/index.html";
    /** Funcionários, horários e configurações, gravados a cada alteração. */
    static final String DADOS = "escala-dados.json";

    private Pastas() {}

    /**
     * No Windows, %APPDATA%\Escala 5x2. Em outros sistemas, ~/.escala-5x2.
     * A propriedade {@code escala.dados} troca a pasta (usada nos testes).
     */
    static Path dados() throws IOException {
        String outra = System.getProperty("escala.dados");
        Path pasta;
        if (outra != null && !outra.isBlank()) {
            pasta = Path.of(outra);
        } else if (System.getenv("APPDATA") != null) {
            pasta = Path.of(System.getenv("APPDATA"), "Escala 5x2");
        } else {
            pasta = Path.of(System.getProperty("user.home"), ".escala-5x2");
        }
        Files.createDirectories(pasta);
        return pasta;
    }

    /**
     * Copia o index.html de dentro do programa para a pasta de dados, sempre por cima, para
     * que uma versão nova do programa traga a página nova. Os dados salvos entram na página
     * antes do código dela rodar, em {@code window.__dadosJava}.
     */
    static Path pagina(Path dados) throws IOException {
        Path destino = dados.resolve("app").resolve("index.html");
        Files.createDirectories(destino.getParent());
        String html;
        try (InputStream in = Pastas.class.getResourceAsStream(PAGINA)) {
            if (in == null) {
                throw new IOException("A página do aplicativo não está dentro do programa.");
            }
            html = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        String salvos = lerDados(dados);
        if (salvos != null) {
            // O Gson escapa <, > e &, então o texto não fecha a tag script.
            String script = "<script>window.__dadosJava=" + new Gson().toJson(salvos) + ";</script>";
            int i = html.indexOf("</head>");
            html = i >= 0 ? html.substring(0, i) + script + html.substring(i) : script + html;
        }
        Files.writeString(destino, html, StandardCharsets.UTF_8);
        return destino;
    }

    /**
     * Lê os dados salvos. Se o arquivo estiver estragado, ele é renomeado (para não ser
     * sobrescrito) e o programa abre como se fosse a primeira vez.
     */
    static String lerDados(Path pasta) throws IOException {
        Path arquivo = pasta.resolve(DADOS);
        if (!Files.exists(arquivo)) {
            return null;
        }
        try {
            String json = Files.readString(arquivo, StandardCharsets.UTF_8);
            JsonParser.parseString(json).getAsJsonObject();
            Files.copy(arquivo, pasta.resolve("escala-dados.copia.json"), StandardCopyOption.REPLACE_EXISTING);
            return json;
        } catch (RuntimeException | IOException ex) {
            Files.move(arquivo, pasta.resolve("escala-dados.com-erro-" + System.currentTimeMillis() + ".json"));
            return null;
        }
    }

    /** Grava os dados num arquivo temporário e troca de uma vez, para nunca deixar o arquivo pela metade. */
    static void salvarDados(Path pasta, String json) throws IOException {
        JsonParser.parseString(json).getAsJsonObject();
        Path temp = Files.createTempFile(pasta, ".dados-", ".json");
        try {
            Files.writeString(temp, json, StandardCharsets.UTF_8);
            try {
                Files.move(temp, pasta.resolve(DADOS), StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp, pasta.resolve(DADOS), StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /** Pasta Documentos do usuário, se existir, para sugerir onde salvar a planilha. */
    static Path documentos() {
        Path casa = Path.of(System.getProperty("user.home"));
        for (String nome : new String[] {"Documents", "Documentos"}) {
            Path p = casa.resolve(nome);
            if (Files.isDirectory(p)) {
                return p;
            }
        }
        return casa;
    }
}
