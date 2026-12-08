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

final class Atualizacao {
    enum Situacao { NOVA, EM_DIA, SEM_RESPOSTA }

    record Nova(String versao, String pagina) {}

    record Resultado(Situacao situacao, Nova nova) {
        static final Resultado EM_DIA = new Resultado(Situacao.EM_DIA, null);
        static final Resultado SEM_RESPOSTA = new Resultado(Situacao.SEM_RESPOSTA, null);
    }

    private Atualizacao() {}

    static Resultado verificar(Versao v, Duration limite) {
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
                return Resultado.SEM_RESPOSTA;
            }
            return interpretar(resposta.body(), v.atual(), v.downloads());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return Resultado.SEM_RESPOSTA;
        } catch (Exception ex) {
            return Resultado.SEM_RESPOSTA;
        }
    }

    static Resultado interpretar(String json, String atual, String paginaPadrao) {
        JsonObject o;
        try {
            o = JsonParser.parseString(json).getAsJsonObject();
        } catch (RuntimeException ex) {
            return Resultado.SEM_RESPOSTA;
        }
        String versao = texto(o, "tag_name", "versao", "version");
        if (versao == null) {
            return Resultado.SEM_RESPOSTA;
        }
        versao = versao.trim().replaceFirst("^[vV]", "");
        if (!versao.matches("\\d+(\\.\\d+)*")) {
            return Resultado.SEM_RESPOSTA;
        }
        if (comparar(versao, atual) <= 0) {
            return Resultado.EM_DIA;
        }
        String pagina = texto(o, "html_url", "pagina", "url");
        if (pagina == null || !(pagina.startsWith("https://") || pagina.startsWith("http://"))) {
            pagina = paginaPadrao;
        }
        return new Resultado(Situacao.NOVA, new Nova(versao, pagina));
    }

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
