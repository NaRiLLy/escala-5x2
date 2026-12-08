package escala;

import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;
import java.time.LocalDate;
import java.util.List;

public record DadosEscala(
        List<String> dias,
        int fase,
        int domf,
        List<Horario> horarios,
        List<Setor> setores) {
    public record Horario(
            String id,
            String nome,
            int ini,
            @SerializedName("int") int intervalo,
            int pausa,
            int fim) {
        public Horario {
            nome = nome == null || nome.isBlank() ? "Horário" : nome.trim();
        }
    }

    public record Setor(String nome, List<Bloco> blocos) {}

    public record Bloco(String horario, int minimo, int preciso, List<Funcionario> funcionarios) {
        public Bloco {
            funcionarios = funcionarios == null ? List.of() : funcionarios;
        }
    }

    public record Funcionario(String nome, String sexo, String dias) {
        public char dia(int i) {
            return dias != null && i < dias.length() ? dias.charAt(i) : 'W';
        }
    }

    public static DadosEscala deJson(String json) {
        DadosEscala d = new Gson().fromJson(json, DadosEscala.class);
        if (d == null || d.dias() == null || d.dias().isEmpty()) {
            throw new IllegalArgumentException("A escala chegou vazia.");
        }
        return d;
    }

    public List<LocalDate> datas() {
        return dias.stream().map(LocalDate::parse).toList();
    }

    public Horario horario(String id) {
        return horarios.stream().filter(h -> h.id().equals(id)).findFirst()
                .orElseGet(() -> horarios.get(0));
    }
}
