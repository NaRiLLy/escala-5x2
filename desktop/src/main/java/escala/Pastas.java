package escala;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

final class Pastas {
    static final String PAGINA = "/escala/app/index.html";
    static final String DADOS = "escala-dados.json";
    static final String COPIAS = "copias";
    static final int COPIAS_GUARDADAS = 30;

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss");

    private Pastas() {}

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
            String script = "<script>window.__dadosJava=" + new Gson().toJson(salvos) + ";</script>";
            int i = html.indexOf("</head>");
            html = i >= 0 ? html.substring(0, i) + script + html.substring(i) : script + html;
        }
        Files.writeString(destino, html, StandardCharsets.UTF_8);
        return destino;
    }

    static String lerDados(Path pasta) throws IOException {
        Path arquivo = pasta.resolve(DADOS);
        if (!Files.exists(arquivo)) {
            return null;
        }
        try {
            String json = Files.readString(arquivo, StandardCharsets.UTF_8);
            JsonParser.parseString(json).getAsJsonObject();
            return json;
        } catch (RuntimeException | IOException ex) {
            Files.move(arquivo, pasta.resolve("escala-dados.com-erro-" + System.currentTimeMillis() + ".json"));
            return null;
        }
    }

    static void salvarDados(Path pasta, String json) throws IOException {
        JsonParser.parseString(json).getAsJsonObject();
        Path atual = pasta.resolve(DADOS);
        if (Files.exists(atual)) {
            Path doDia = pasta.resolve(COPIAS).resolve("escala-dados-" + LocalDate.now() + ".json");
            if (!Files.exists(doDia)) {
                Files.createDirectories(doDia.getParent());
                Files.copy(atual, doDia);
                limparCopias(pasta);
            }
        }
        gravar(atual, json);
    }

    static Path copiaDeSeguranca(Path pasta, String motivo) throws IOException {
        Path atual = pasta.resolve(DADOS);
        if (!Files.exists(atual)) {
            return null;
        }
        String limpo = motivo == null ? "" : motivo.toLowerCase().replaceAll("[^a-z0-9-]", "");
        Path copia = pasta.resolve(COPIAS).resolve("escala-dados-" + LocalDateTime.now().format(HORA)
                + (limpo.isEmpty() ? "" : "-" + limpo) + ".json");
        Files.createDirectories(copia.getParent());
        Files.copy(atual, copia, StandardCopyOption.REPLACE_EXISTING);
        limparCopias(pasta);
        return copia;
    }

    static int restaurar(Path pasta, Path copia) throws IOException {
        String json = Files.readString(copia, StandardCharsets.UTF_8);
        JsonObject o;
        try {
            o = JsonParser.parseString(json).getAsJsonObject();
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("o arquivo não é uma cópia do Escala 5x2");
        }
        if (!o.has("emps") || !o.get("emps").isJsonArray()) {
            throw new IllegalArgumentException("o arquivo não é uma cópia do Escala 5x2");
        }
        copiaDeSeguranca(pasta, "antes-de-restaurar");
        gravar(pasta.resolve(DADOS), json);
        return o.getAsJsonArray("emps").size();
    }

    static void limparCopias(Path pasta) throws IOException {
        Path dir = pasta.resolve(COPIAS);
        if (!Files.isDirectory(dir)) {
            return;
        }
        List<Path> copias;
        try (Stream<Path> l = Files.list(dir)) {
            copias = l.filter(p -> p.getFileName().toString().endsWith(".json"))
                    .sorted(Comparator.comparing(Pastas::modificado).reversed()
                            .thenComparing(Comparator.<Path>naturalOrder().reversed()))
                    .toList();
        }
        for (int i = COPIAS_GUARDADAS; i < copias.size(); i++) {
            Files.deleteIfExists(copias.get(i));
        }
    }

    private static long modificado(Path p) {
        try {
            return Files.getLastModifiedTime(p).toMillis();
        } catch (IOException ex) {
            return 0;
        }
    }

    private static void gravar(Path destino, String json) throws IOException {
        Path temp = Files.createTempFile(destino.getParent(), ".dados-", ".json");
        try {
            Files.writeString(temp, json, StandardCharsets.UTF_8);
            try {
                Files.move(temp, destino, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp, destino, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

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
