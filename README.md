# Escala 5x2 do mercado

Aplicativo web e planilha para montar a escala de folgas de um mercado na jornada 5x2
(cinco dias de trabalho e dois de folga), com controle de férias e hora extra.

## Conteúdo

| Arquivo | O que é |
| --- | --- |
| `index.html` | O aplicativo. Página única, sem instalação: basta abrir no navegador. Os dados ficam salvos no próprio navegador. |
| `Escala de folgas 5x2.xlsx` | Planilha pronta para imprimir, uma aba por setor, com instruções e resumo. É o modelo que o programa para Windows preenche na hora de imprimir. |
| `desktop/` | O programa para Windows, em Java. Abre o mesmo `index.html` numa janela própria. |
| `templates/` | Modelos de escala originais do mercado, usados como referência de layout. O programa para Windows não usa esses arquivos. |

## O aplicativo

- **Escala** — montagem automática das folgas por setor e por turno, uma semana por vez,
  com contagem de quantas pessoas estão em serviço em cada dia.
- **Funcionários** — cadastro com setor, sexo, horário, admissão, folga fixa, hora extra e férias.
  O período aquisitivo de férias é calculado a partir da data de admissão.
- **Horários** — tabela de horários da loja, editável. Entrada, início e duração do intervalo e
  saída de cada horário, com as horas por dia e na semana calculadas e conferidas contra a lei.
  Dá para criar outros horários, como um intermediário, e vincular cada funcionário a um deles.
- **Quantos preciso?** — mínimo de pessoas por setor e horário e quantas faltam.
- **Exportação** — gera um arquivo Excel no mesmo layout dos modelos do mercado,
  uma aba por setor, com X marcando as folgas.

### Setores

Açougue, Padaria, Hortifrúti, Balconista, Caixa, Reposição e Limpeza.

### Horários

Dois horários vêm calculados a partir da jornada semanal:

- Manhã: 06:30 às 15:54, intervalo das 10:30 às 11:30
- Tarde: 11:36 às 21:00, intervalo das 15:36 às 16:36

Ambos podem ser alterados na aba Horários, e outros podem ser criados. Cada alteração é
conferida contra o limite semanal, o intervalo mínimo, as 11 h entre jornadas e a faixa
de funcionamento da loja.

## Regras trabalhistas aplicadas

- Duas folgas por semana e no máximo cinco dias de trabalho, conforme a EC 141/2026
  e o Decreto 13.173/2026: 42 h semanais até 15/12/2027 e 40 h a partir de 16/12/2027.
- Intervalo de 1 h para jornadas acima de 6 h (CLT, art. 71).
- No mínimo 11 h entre duas jornadas (art. 66) e no máximo 6 dias seguidos de trabalho (art. 67).
- Domingo: homens folgam ao menos 1 a cada 3 domingos (Lei 10.101/2000, art. 6º).
  Para as mulheres, a frequência é escolhida nas configurações; o art. 386 da CLT
  prevê revezamento quinzenal.
- Hora extra: até 2 h por dia (art. 59), com adicional mínimo de 50%.
- Férias: direito após 12 meses, concessão em até 12 meses depois (art. 137),
  pagamento até 2 dias antes e fracionamento conforme o art. 134.

Convenções coletivas e feriados municipais não estão modelados e podem alterar as regras.
Confirme com o contador ou o sindicato antes de aplicar a escala.

## Como usar

Abra `index.html` no navegador. Para começar com dados de exemplo, use o botão
"Carregar 50 funcionários de teste" na aba Funcionários.

## Programa para Windows

A pasta `desktop/` transforma o aplicativo num programa Java para Windows. É o mesmo
`index.html`, aberto numa janela própria, sem navegador e sem internet.

### Baixar e abrir

1. No GitHub, abra a aba **Actions**, entre na execução mais recente de
   **Programa para Windows** e baixe o arquivo **Escala-5x2-Windows** (o download pede login
   no GitHub e fica disponível por 90 dias; para gerar de novo, use **Run workflow**).
2. Descompacte o arquivo em qualquer pasta, por exemplo em `Documentos`.
3. Abra a pasta `Escala 5x2` e dê dois cliques em **`Escala 5x2.exe`**. O Java já vem dentro
   da pasta, não é preciso instalar nada.

Quando o WiX está disponível no GitHub, a mesma execução também gera
**Escala-5x2-Instalador**, um instalador que cria atalhos na área de trabalho e no menu Iniciar.

### Imprimir a escala

O botão **Gerar planilha para imprimir** pergunta onde salvar e preenche uma cópia de
`Escala de folgas 5x2.xlsx`, a planilha da raiz do repositório. O layout é o dela: cores,
fontes, cabeçalho, uma aba por setor, a linha "Trabalhando no dia", que fica vermelha abaixo
do mínimo, e a configuração de impressão em paisagem com uma página de largura. Cada aba de
setor é refeita com os dias, horários e funcionários da escala, e as abas COMO USAR e RESUMO
são atualizadas. Depois de salvar, a planilha abre no Excel. Para imprimir, use Ctrl+P.

A planilha vai dentro do programa. Para mudar o layout impresso, altere
`Escala de folgas 5x2.xlsx` e gere o programa de novo.

### Onde ficam os dados

Em `%APPDATA%\Escala 5x2\escala-dados.json`, gravado a cada alteração. Na abertura,
o programa guarda uma cópia em `escala-dados.copia.json`.

### Gerar o programa no próprio computador

Com o Java 21 (JDK) instalado, dê dois cliques em `desktop\gerar-exe.bat`. O programa fica
em `desktop\target\programa\Escala 5x2`.

### Para quem desenvolve

```
cd desktop
./mvnw package      # compila, roda os testes e gera target/app/escala-5x2.jar
java -jar target/app/escala-5x2.jar
```

- `escala.Aplicativo` abre o `index.html` num WebView do JavaFX e expõe `window.javaApp`.
- `escala.Ponte` recebe a escala montada pela página (`javaApp.exportar`) e os dados a gravar
  (`javaApp.salvarDados`).
- `escala.PlanilhaEscala` preenche a planilha com o Apache POI.
- O `index.html` e a planilha entram no programa direto da raiz do repositório, sem cópia.
- `ProgramaAbertoTest` abre o programa de verdade e tira capturas de tela. Só roda quando
  pedido, porque precisa de tela:
  `xvfb-run ./mvnw test -Dtest=ProgramaAbertoTest -Dprograma.saida=saida -Dprograma.etapa=1`.
