package escala;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/**
 * O que o index.html enxerga como {@code window.javaApp}: gravar os dados, gerar a planilha
 * para imprimir, fazer e restaurar cópias de segurança e abrir a página da versão nova.
 */
public final class Ponte {

    private static final DateTimeFormatter ARQUIVO = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final Stage janela;
    private final Application app;
    private final Path pastaDados;
    private File ultimaPasta;
    private boolean avisouErroAoSalvar;

    /** Pergunta onde salvar. Recebe o nome sugerido e devolve o arquivo, ou null se cancelar. */
    Function<String, File> escolherArquivo = nome -> perguntarOndeSalvar(nome, "Planilha do Excel (*.xlsx)", "*.xlsx");
    /** Pergunta onde salvar a cópia de segurança. */
    Function<String, File> escolherCopia = nome -> perguntarOndeSalvar(nome, "Cópia do Escala 5x2 (*.json)", "*.json");
    /** Pergunta qual cópia restaurar, ou null se cancelar. */
    Supplier<File> escolherRestauracao = this::perguntarQualRestaurar;
    /** Abre a planilha salva no programa padrão (o Excel), para imprimir. */
    Consumer<File> abrirArquivo = this::abrirNoExcel;
    /** Abre um endereço no navegador ou uma pasta no Explorer. */
    Consumer<URI> abrirEndereco = this::abrirNoSistema;
    /** Mostra uma mensagem para a pessoa. */
    Consumer<String> avisar = this::mostrarAviso;
    /** Recarrega a página com os dados do arquivo (depois de restaurar uma cópia). */
    Runnable recarregar = () -> {};
    /** Página da versão nova, quando houver. */
    Supplier<String> paginaDaAtualizacao = () -> null;

    Ponte(Stage janela, Application app, Path pastaDados) {
        this.janela = janela;
        this.app = app;
        this.pastaDados = pastaDados;
    }

    // ------------------------------------------------------------------ dados

    /** Chamado pela página a cada alteração, com tudo o que foi cadastrado. */
    public boolean salvarDados(String json) {
        try {
            Pastas.salvarDados(pastaDados, json);
            return true;
        } catch (IOException | RuntimeException ex) {
            if (!avisouErroAoSalvar) {
                avisouErroAoSalvar = true;
                avisar.accept("Não foi possível salvar os dados em " + pastaDados + ": " + ex.getMessage());
            }
            return false;
        }
    }

    /** Guarda uma cópia agora, antes de a página apagar muita coisa. */
    public void copiaDeSeguranca(String motivo) {
        try {
            Pastas.copiaDeSeguranca(pastaDados, motivo);
        } catch (IOException | RuntimeException ex) {
            avisar.accept("Não foi possível guardar a cópia de segurança: " + ex.getMessage());
        }
    }

    /** Salva uma cópia dos dados onde a pessoa escolher (um pen drive, por exemplo). */
    public void fazerCopia() {
        Platform.runLater(() -> {
            Path atual = pastaDados.resolve(Pastas.DADOS);
            if (!Files.exists(atual)) {
                avisar.accept("Ainda não há dados para copiar.");
                return;
            }
            File destino = escolherCopia.apply("Escala 5x2 - cópia de segurança - "
                    + LocalDate.now().format(ARQUIVO) + ".json");
            if (destino == null) {
                return;
            }
            try {
                Files.copy(atual, destino.toPath(), StandardCopyOption.REPLACE_EXISTING);
                ultimaPasta = destino.getParentFile();
                avisar.accept("Cópia salva em:\n" + destino
                        + "\n\nPara voltar a ela, use \"Restaurar uma cópia\".");
            } catch (IOException ex) {
                avisar.accept("Não foi possível salvar a cópia em " + destino + ": " + ex.getMessage());
            }
        });
    }

    /** Troca os dados atuais pelos de uma cópia escolhida pela pessoa. */
    public void restaurarCopia() {
        Platform.runLater(() -> {
            File origem = escolherRestauracao.get();
            if (origem == null) {
                return;
            }
            try {
                int n = Pastas.restaurar(pastaDados, origem.toPath());
                recarregar.run();
                avisar.accept("Cópia restaurada: " + n + " funcionário(s).\n\n"
                        + "Os dados que estavam abertos foram guardados na pasta de cópias.");
            } catch (IllegalArgumentException ex) {
                avisar.accept("Não foi possível restaurar: " + ex.getMessage() + ".");
            } catch (IOException ex) {
                avisar.accept("Não foi possível restaurar a cópia: " + ex.getMessage());
            }
        });
    }

    public void abrirPastaDados() {
        abrirEndereco.accept(pastaDados.toUri());
    }

    /** Abre a página para baixar a versão nova. */
    public void baixarAtualizacao() {
        String pagina = paginaDaAtualizacao.get();
        if (pagina != null && (pagina.startsWith("https://") || pagina.startsWith("http://"))) {
            abrirEndereco.accept(URI.create(pagina));
        }
    }

    // ------------------------------------------------------------------ imprimir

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

    // ------------------------------------------------------------------ janelas do sistema

    private File pastaInicial() {
        return ultimaPasta != null && ultimaPasta.isDirectory() ? ultimaPasta : Pastas.documentos().toFile();
    }

    private File perguntarOndeSalvar(String nome, String tipo, String extensao) {
        FileChooser fc = new FileChooser();
        fc.setTitle(extensao.endsWith("xlsx") ? "Salvar a escala para imprimir" : "Salvar uma cópia de segurança");
        fc.getExtensionFilters().setAll(List.of(new FileChooser.ExtensionFilter(tipo, extensao)));
        fc.setInitialDirectory(pastaInicial());
        fc.setInitialFileName(nome);
        return fc.showSaveDialog(janela);
    }

    private File perguntarQualRestaurar() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Restaurar uma cópia de segurança");
        fc.getExtensionFilters().setAll(List.of(new FileChooser.ExtensionFilter("Cópia do Escala 5x2 (*.json)", "*.json")));
        Path copias = pastaDados.resolve(Pastas.COPIAS);
        fc.setInitialDirectory(Files.isDirectory(copias) ? copias.toFile() : pastaInicial());
        return fc.showOpenDialog(janela);
    }

    private void abrirNoExcel(File arquivo) {
        emSegundoPlano(() -> {
            try {
                abrir(arquivo.toURI());
                Platform.runLater(() -> avisar.accept("Planilha salva em:\n" + arquivo
                        + "\n\nEla vai abrir no Excel. Para imprimir, use Ctrl+P."));
            } catch (Exception ex) {
                Platform.runLater(() -> avisar.accept("Planilha salva em:\n" + arquivo
                        + "\n\nNão consegui abrir o Excel sozinho. Abra o arquivo e use Ctrl+P para imprimir."));
            }
        });
    }

    private void abrirNoSistema(URI endereco) {
        emSegundoPlano(() -> {
            try {
                abrir(endereco);
            } catch (Exception ex) {
                Platform.runLater(() -> avisar.accept("Não consegui abrir " + endereco + "."));
            }
        });
    }

    /** Arquivo ou pasta: o programa padrão do Windows. Endereço da internet: o navegador. */
    private void abrir(URI endereco) throws IOException {
        boolean web = "http".equals(endereco.getScheme()) || "https".equals(endereco.getScheme());
        if (Desktop.isDesktopSupported()) {
            Desktop d = Desktop.getDesktop();
            if (web && d.isSupported(Desktop.Action.BROWSE)) {
                d.browse(endereco);
                return;
            }
            if (!web && d.isSupported(Desktop.Action.OPEN)) {
                d.open(new File(endereco));
                return;
            }
        }
        app.getHostServices().showDocument(endereco.toString());
    }

    private static void emSegundoPlano(Runnable r) {
        Thread t = new Thread(r, "abrir-no-sistema");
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
