# Escala 5x2 do mercado

Aplicativo web e planilha para montar a escala de folgas de um mercado na jornada 5x2
(cinco dias de trabalho e dois de folga), com controle de férias e hora extra.

## Conteúdo

| Arquivo | O que é |
| --- | --- |
| `index.html` | O aplicativo. Página única, sem instalação: basta abrir no navegador. Os dados ficam salvos no próprio navegador. |
| `Escala de folgas 5x2.xlsx` | Planilha pronta para imprimir, uma aba por setor, com instruções e resumo. |
| `templates/` | Modelos de escala originais do mercado, usados como referência de layout. |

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
