package escala;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

/**
 * Procura uma versão nova do programa. Qualquer problema (sem internet, endereço fora do ar,
 * repositório privado, resposta estranha) é tratado como "não há versão nova": a verificação
 * nunca atrapalha quem só quer usar o programa.
 */
final class Atualizacao {

    /** Versão disponível e a página onde baixá-la. */
    record Nova(String versao, String pagina) {}

    private Atualizacao() {}

    static Optional<Nova> verificar(Versao v, Duration limite) {
        try {
            HttpClient cliente = HttpClient.newBuilder()
                    .connectTimeout(limite)
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .proxy(ProxySelector.getDefault())
                    .build();
            HttpRequest pedido = HttpRequest.newBuilder(v.verificacao())
                    .timeout(limite)
                    .header("Accept", "application/vnd.github+json, application/json")
                    .header("User-Agent", "Escala5x2/" + v.atual())
                    .GET()
                    .build();
            HttpResponse<String> resposta = cliente.send(pedido, HttpResponse.BodyHandlers.ofString());
            if (resposta.statusCode() != 200) {
                return Optional.empty();
            }
            return interpretar(resposta.body(), v.atual(), v.downloads());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    /**
     * Entende a resposta da última Release do GitHub ({@code tag_name}, {@code html_url}) ou um
     * JSON simples ({@code versao}, {@code pagina}).
     */
    static Optional<Nova> interpretar(String json, String atual, String paginaPadrao) {
        JsonObject o;
        try {
            o = JsonParser.parseString(json).getAsJsonObject();
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
        String versao = texto(o, "tag_name", "versao", "version");
        if (versao == null) {
            return Optional.empty();
        }
        versao = versao.trim().replaceFirst("^[vV]", "");
        if (!versao.matches("\\d+(\\.\\d+)*") || comparar(versao, atual) <= 0) {
            return Optional.empty();
        }
        String pagina = texto(o, "html_url", "pagina", "url");
        if (pagina == null || !(pagina.startsWith("https://") || pagina.startsWith("http://"))) {
            pagina = paginaPadrao;
        }
        return Optional.of(new Nova(versao, pagina));
    }

    /** Compara versões número a número: 1.10.0 é maior que 1.9.2, e 1.2 é igual a 1.2.0. */
    static int comparar(String a, String b) {
        String[] x = a.replaceFirst("^[vV]", "").split("[.\\-+]");
        String[] y = b.replaceFirst("^[vV]", "").split("[.\\-+]");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int c = Long.compare(numero(x, i), numero(y, i));
            if (c != 0) {
                return c;
            }
        }
        return 0;
    }

    private static long numero(String[] partes, int i) {
        if (i >= partes.length) {
            return 0;
        }
        String d = partes[i].replaceFirst("^(\\d*).*$", "$1");
        return d.isEmpty() ? 0 : Long.parseLong(d.length() > 18 ? d.substring(0, 18) : d);
    }

    private static String texto(JsonObject o, String... nomes) {
        for (String n : nomes) {
            JsonElement e = o.get(n);
            if (e != null && e.isJsonPrimitive()) {
                return e.getAsString();
            }
        }
        return null;
    }
}
