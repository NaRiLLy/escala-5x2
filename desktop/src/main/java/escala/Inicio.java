package escala;

import javafx.application.Application;

/**
 * Ponto de entrada do programa. Fica separado de {@link Aplicativo} para o JavaFX
 * funcionar a partir de um JAR único.
 */
public final class Inicio {

    private Inicio() {}

    public static void main(String[] args) {
        Application.launch(Aplicativo.class, args);
    }
}
