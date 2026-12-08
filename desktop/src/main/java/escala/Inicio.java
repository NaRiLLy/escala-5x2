package escala;

import javafx.application.Application;

public final class Inicio {
    private Inicio() {}

    public static void main(String[] args) {
        System.setProperty("java.net.useSystemProxies", "true");
        Application.launch(Aplicativo.class, args);
    }
}
