package escala;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/**
 * O que o index.html enxerga como {@code window.javaApp}. O botão de imprimir da página
 * chama {@link #exportar(String)} com a escala já montada.
 */
public final class Ponte {

    private static final DateTimeFormatter ARQUIVO = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final Stage janela;
    private final Application app;
    private final Path pastaDados;
    private File ultimaPasta;

    /** Pergunta onde salvar. Recebe o nome sugerido e devolve o arquivo, ou null se cancelar. */
    Function<String, File> escolherArquivo = this::perguntarOndeSalvar;
    /** Abre a planilha salva no programa padrão (o Excel), para imprimir. */
    Consumer<File> abrirArquivo = this::abrirNoExcel;
    /** Mostra uma mensagem para a pessoa. */
    Consumer<String> avisar = this::mostrarAviso;

    Ponte(Stage janela, Application app, Path pastaDados) {
        this.janela = janela;
        this.app = app;
        this.pastaDados = pastaDados;
    }

    /** Chamado pela página a cada alteração, com tudo o que foi cadastrado. */
    public void salvarDados(String json) {
        try {
            Pastas.salvarDados(pastaDados, json);
        } catch (IOException | RuntimeException ex) {
            if (!avisouErroAoSalvar) {
                avisouErroAoSalvar = true;
                avisar.accept("Não foi possível salvar os dados em " + pastaDados + ": " + ex.getMessage());
            }
        }
    }

    private boolean avisouErroAoSalvar;

    /** Chamado pela página. Recebe a escala em JSON e gera a planilha para impressão. */
    public void exportar(String json) {
        DadosEscala dados;
        try {
            dados = DadosEscala.deJson(json);
        } catch (RuntimeException ex) {
            avisar.accept("Não foi possível ler a escala: " + ex.getMessage());
            return;
        }
        // Sai da chamada do JavaScript antes de abrir a janela de salvar.
        Platform.runLater(() -> salvar(dados));
    }

    void salvar(DadosEscala dados) {
        var datas = dados.datas();
        String nome = "Escala de folgas 5x2 - " + datas.get(0).format(ARQUIVO)
                + " a " + datas.get(datas.size() - 1).format(ARQUIVO) + ".xlsx";
        File arquivo = escolherArquivo.apply(nome);
        if (arquivo == null) {
            return;
        }
        if (!arquivo.getName().toLowerCase().endsWith(".xlsx")) {
            arquivo = new File(arquivo.getParentFile(), arquivo.getName() + ".xlsx");
        }
        try {
            gravar(dados, arquivo.toPath());
        } catch (FileSystemException ex) {
            avisar.accept("Não foi possível salvar em " + arquivo + ".\n\n"
                    + "Se essa planilha estiver aberta no Excel, feche-a e tente de novo.");
            return;
        } catch (IOException | RuntimeException ex) {
            avisar.accept("Não foi possível gerar a planilha: " + ex.getMessage());
            return;
        }
        ultimaPasta = arquivo.getParentFile();
        abrirArquivo.accept(arquivo);
    }

    /** Gera num arquivo temporário e só então substitui o destino. */
    static void gravar(DadosEscala dados, Path destino) throws IOException {
        Path pasta = destino.toAbsolutePath().getParent();
        Path temp = Files.createTempFile(pasta, ".escala-", ".xlsx");
        try {
            try (OutputStream out = Files.newOutputStream(temp)) {
                PlanilhaEscala.gerar(dados, out);
            }
            Files.move(temp, destino, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private File perguntarOndeSalvar(String nome) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Salvar a escala para imprimir");
        fc.getExtensionFilters().setAll(List.of(new FileChooser.ExtensionFilter("Planilha do Excel (*.xlsx)", "*.xlsx")));
        File pasta = ultimaPasta != null && ultimaPasta.isDirectory() ? ultimaPasta : Pastas.documentos().toFile();
        fc.setInitialDirectory(pasta);
        fc.setInitialFileName(nome);
        return fc.showSaveDialog(janela);
    }

    private void abrirNoExcel(File arquivo) {
        Thread t = new Thread(() -> {
            try {
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                    Desktop.getDesktop().open(arquivo);
                } else {
                    app.getHostServices().showDocument(arquivo.toURI().toString());
                }
                Platform.runLater(() -> avisar.accept("Planilha salva em:\n" + arquivo
                        + "\n\nEla vai abrir no Excel. Para imprimir, use Ctrl+P."));
            } catch (Exception ex) {
                Platform.runLater(() -> avisar.accept("Planilha salva em:\n" + arquivo
                        + "\n\nNão consegui abrir o Excel sozinho. Abra o arquivo e use Ctrl+P para imprimir."));
            }
        }, "abrir-planilha");
        t.setDaemon(true);
        t.start();
    }

    private void mostrarAviso(String texto) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, texto);
        a.setTitle("Escala 5x2");
        a.setHeaderText(null);
        a.initOwner(janela);
        a.show();
    }
}
