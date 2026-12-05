package escala;

import java.io.InputStream;
import java.nio.file.Path;
import javafx.application.Application;
import javafx.concurrent.Worker;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javafx.stage.Screen;
import javafx.stage.Stage;
import netscape.javascript.JSObject;

/**
 * A janela do programa: o mesmo aplicativo do index.html, aberto num navegador embutido,
 * com o botão de imprimir ligado ao Java para preencher a planilha da raiz do repositório.
 */
public class Aplicativo extends Application {

    /** Mantida aqui porque o navegador embutido só guarda uma referência fraca a ela. */
    private Ponte ponte;
    private WebView web;

    @Override
    public void start(Stage janela) throws Exception {
        Path dados = Pastas.dados();
        Path pagina = Pastas.pagina(dados);

        web = new WebView();
        WebEngine motor = web.getEngine();
        // Os dados ficam em escala-dados.json, gravado pela ponte a cada alteração. O
        // armazenamento do navegador embutido também fica nesta pasta, como reserva.
        motor.setUserDataDirectory(dados.resolve("navegador").toFile());

        ponte = new Ponte(janela, this, dados);
        motor.setOnAlert(ev -> ponte.avisar.accept(ev.getData()));
        motor.getLoadWorker().stateProperty().addListener((obs, antes, agora) -> {
            if (agora == Worker.State.SUCCEEDED) {
                ligarPonte(motor);
            }
        });
        motor.load(pagina.toUri().toString());

        Rectangle2D tela = Screen.getPrimary().getVisualBounds();
        Scene cena = new Scene(web, Math.min(1320, tela.getWidth() * 0.95), Math.min(900, tela.getHeight() * 0.92));
        janela.setTitle("Escala 5x2 do mercado");
        try (InputStream icone = Aplicativo.class.getResourceAsStream("/escala/icone.png")) {
            if (icone != null) {
                janela.getIcons().add(new Image(icone));
            }
        }
        janela.setScene(cena);
        janela.show();
    }

    private void ligarPonte(WebEngine motor) {
        JSObject janelaJs = (JSObject) motor.executeScript("window");
        janelaJs.setMember("javaApp", ponte);
        // Grava já o que a página carregou (na primeira vez, os funcionários de exemplo).
        motor.executeScript("typeof save==='function'&&save()");
        motor.executeScript("(function(){var b=document.querySelector('button[onclick=\"baixar()\"]');"
                + "if(b)b.textContent='Gerar planilha para imprimir';})()");
    }

    WebView web() {
        return web;
    }

    Ponte ponte() {
        return ponte;
    }
}
