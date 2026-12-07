package escala;

import com.google.gson.Gson;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.image.Image;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javafx.stage.Screen;
import javafx.stage.Stage;
import netscape.javascript.JSObject;

/**
 * A janela do programa: o mesmo aplicativo do index.html, aberto num navegador embutido,
 * ligado ao Java para gravar os dados, imprimir e avisar quando há versão nova.
 */
public class Aplicativo extends Application {

    private static final Gson GSON = new Gson();

    /** Mantida aqui porque o navegador embutido só guarda uma referência fraca a ela. */
    private Ponte ponte;
    private WebView web;
    private Path dados;
    private Versao versao;
    private volatile Atualizacao.Nova nova;
    private boolean paginaPronta;
    private boolean avisouAtualizacao;

    @Override
    public void start(Stage janela) throws Exception {
        dados = Pastas.dados();
        versao = Versao.doPrograma();

        // Procura versão nova em segundo plano, sem atrasar a abertura.
        CompletableFuture.supplyAsync(() -> Atualizacao.verificar(versao, Duration.ofSeconds(8)))
                .thenAccept(r -> r.ifPresent(n -> Platform.runLater(() -> {
                    nova = n;
                    avisarAtualizacao();
                })));

        web = new WebView();
        WebEngine motor = web.getEngine();
        motor.setUserDataDirectory(dados.resolve("navegador").toFile());

        ponte = new Ponte(janela, this, dados);
        ponte.recarregar = this::carregarPagina;
        ponte.paginaDaAtualizacao = () -> nova != null ? nova.pagina() : versao.downloads();
        motor.setOnAlert(ev -> ponte.avisar.accept(ev.getData()));
        motor.setConfirmHandler(pergunta -> confirmar(janela, pergunta));
        motor.getLoadWorker().stateProperty().addListener((obs, antes, agora) -> {
            if (agora == Worker.State.SUCCEEDED) {
                ligarPonte(motor);
            }
        });
        carregarPagina();

        Rectangle2D tela = Screen.getPrimary().getVisualBounds();
        Scene cena = new Scene(web, Math.min(1320, tela.getWidth() * 0.95), Math.min(900, tela.getHeight() * 0.92));
        janela.setTitle("Escala 5x2 do mercado (versão " + versao.atual() + ")");
        try (InputStream icone = Aplicativo.class.getResourceAsStream("/escala/icone.png")) {
            if (icone != null) {
                janela.getIcons().add(new Image(icone));
            }
        }
        janela.setScene(cena);
        janela.show();
    }

    /** Gera a página com os dados do arquivo e abre. Usado ao iniciar e depois de restaurar uma cópia. */
    void carregarPagina() {
        paginaPronta = false;
        avisouAtualizacao = false;
        try {
            web.getEngine().load(Pastas.pagina(dados).toUri().toString());
        } catch (java.io.IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private void ligarPonte(WebEngine motor) {
        JSObject janelaJs = (JSObject) motor.executeScript("window");
        janelaJs.setMember("javaApp", ponte);
        // Grava já o que a página carregou (e mostra a hora do salvamento).
        motor.executeScript("typeof save==='function'&&save()");
        motor.executeScript("(function(){var b=document.querySelector('button[onclick=\"baixar()\"]');"
                + "if(b)b.textContent='Gerar planilha para imprimir';})()");
        motor.executeScript("typeof ligarJava==='function'&&ligarJava(" + GSON.toJson(Map.of(
                "versao", versao.atual(), "pasta", dados.toAbsolutePath().toString())) + ")");
        paginaPronta = true;
        avisarAtualizacao();
    }

    /** Mostra o aviso de versão nova assim que a página e a resposta estiverem prontas (uma vez por página aberta). */
    private void avisarAtualizacao() {
        if (nova == null || !paginaPronta || avisouAtualizacao) {
            return;
        }
        avisouAtualizacao = true;
        web.getEngine().executeScript("typeof novaVersao==='function'&&novaVersao("
                + GSON.toJson(nova.versao()) + "," + GSON.toJson(versao.atual()) + ")");
    }

    private static boolean confirmar(Stage janela, String pergunta) {
        ButtonType sim = new ButtonType("Sim", ButtonBar.ButtonData.OK_DONE);
        ButtonType nao = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, pergunta, sim, nao);
        a.setTitle("Escala 5x2");
        a.setHeaderText(null);
        a.initOwner(janela);
        Optional<ButtonType> r = a.showAndWait();
        return r.isPresent() && r.get() == sim;
    }

    WebView web() {
        return web;
    }

    Ponte ponte() {
        return ponte;
    }
}
