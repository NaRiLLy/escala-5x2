package escala;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.util.Properties;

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
        String url = System.getProperty("escala.atualizacao.url", p.getProperty("atualizacao.url"));
        return new Versao(p.getProperty("versao"), URI.create(url), p.getProperty("downloads.url"));
    }
}
