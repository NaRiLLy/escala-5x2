package escala;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.util.Properties;

/**
 * A versão do programa e onde procurar atualizações. Tudo vem de {@code versao.properties},
 * preenchido na compilação com a versão do pom.xml, a mesma que o jpackage usa no .exe.
 *
 * @param atual versão deste programa, por exemplo 1.1.0
 * @param verificacao endereço consultado ao abrir (a última Release do GitHub ou um JSON com
 *     {@code {"versao": "1.2.0", "pagina": "https://..."}})
 * @param downloads página aberta para baixar a versão nova, se a resposta não trouxer outra
 */
record Versao(String atual, URI verificacao, String downloads) {

    static Versao doPrograma() {
        Properties p = new Properties();
        try (InputStream in = Versao.class.getResourceAsStream("/escala/versao.properties")) {
            if (in == null) {
                throw new IOException("versao.properties não está dentro do programa");
            }
            p.load(in);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        // Os testes trocam o endereço por um servidor local.
        String url = System.getProperty("escala.atualizacao.url", p.getProperty("atualizacao.url"));
        return new Versao(p.getProperty("versao"), URI.create(url), p.getProperty("downloads.url"));
    }
}
