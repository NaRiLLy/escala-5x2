# Escala 5x2 do mercado

Programa para montar a escala de folgas de um mercado na jornada 5x2 (cinco dias de trabalho e
dois de folga), com controle de férias e hora extra, e imprimir a escala numa planilha do Excel.

## Baixar e instalar

Baixe a versão mais recente na página
[Releases](https://github.com/NaRiLLy/escala-5x2/releases/latest):

- **Escala-5x2-X.Y.Z-Instalador.exe**: instala o programa com atalhos na área de trabalho e no
  menu Iniciar. Não pede permissão de administrador.
- **Escala-5x2-X.Y.Z-Windows.zip**: sem instalar. Descompacte, abra a pasta `Escala 5x2` e dê
  dois cliques em **Escala 5x2.exe**.

O Java já vem dentro do programa. Se o Windows avisar "O Windows protegeu o computador", clique
em **Mais informações** e depois em **Executar assim mesmo**.

Também dá para usar sem instalar nada, abrindo o `index.html` no navegador. Nesse caso os dados
ficam salvos no próprio navegador.

## Como usar

Na primeira vez o programa abre vazio, com os passos para montar a primeira escala:

1. Confira a jornada e a data de início em **Configurações**.
2. Confira os horários da loja na aba **Horários**.
3. Cadastre os funcionários na aba **Funcionários**: nome, setor, sexo e data de admissão.
4. Volte para a aba **Escala**. A escala é montada sozinha.
5. Clique em **Gerar planilha para imprimir**, escolha onde salvar e use Ctrl+P no Excel.

As abas:

- **Escala**: folgas por setor e por horário, uma semana por vez, com quantas pessoas estão em
  serviço em cada dia.
- **Funcionários**: setor, sexo, horário, admissão, folga fixa, hora extra e férias.
- **Horários**: entrada, intervalo e saída de cada horário, conferidos contra a lei. Dá para
  criar outros, como um intermediário.
- **Quantos preciso?**: mínimo de pessoas por setor e horário e quantas faltam.

Setores: Açougue, Padaria, Hortifrúti, Balconista, Caixa, Reposição e Limpeza.

## Atualizações

Toda vez que abre, o programa procura uma versão nova nas Releases deste repositório. Se houver,
aparece no topo o aviso **Há uma versão nova do programa**, com o botão para baixar. Para
atualizar, instale a versão nova por cima; os dados continuam. Sem internet, o programa abre
normalmente.

O resultado da verificação aparece no quadro **Dados e cópias de segurança**, ao lado da versão.

## Dados e cópias de segurança

Tudo o que é cadastrado fica em `%APPDATA%\Escala 5x2\escala-dados.json` e é salvo sozinho a
cada alteração. O quadro **Dados e cópias de segurança** mostra a pasta e a hora do último
salvamento.

- Todo dia o programa guarda uma cópia na pasta `copias`, e também antes de "Remover todos" e de
  restaurar. Ficam as 30 mais recentes.
- **Salvar uma cópia em outro lugar**: grava os dados num pen drive ou em outra pasta.
- **Restaurar uma cópia**: volta os dados de uma cópia.
- **Abrir a pasta dos dados**: abre a pasta no Explorer.

## Regras trabalhistas aplicadas

- Duas folgas por semana e no máximo cinco dias de trabalho, conforme a EC 141/2026 e o
  Decreto 13.173/2026: 42 h semanais até 15/12/2027 e 40 h a partir de 16/12/2027.
- Intervalo de 1 h para jornadas acima de 6 h (CLT, art. 71).
- No mínimo 11 h entre duas jornadas (art. 66) e no máximo 6 dias seguidos de trabalho (art. 67).
- Domingo: homens folgam ao menos 1 a cada 3 domingos (Lei 10.101/2000, art. 6º). Para as
  mulheres, a frequência é escolhida nas configurações; o art. 386 da CLT prevê revezamento
  quinzenal.
- Hora extra: até 2 h por dia (art. 59), com adicional mínimo de 50%.
- Férias: direito após 12 meses, concessão em até 12 meses depois (art. 137), pagamento até
  2 dias antes e fracionamento conforme o art. 134.

Convenções coletivas e feriados municipais não estão modelados e podem alterar as regras.
Confirme com o contador ou o sindicato antes de aplicar a escala.

## Para quem desenvolve

O programa (`desktop/`) é em Java 21 com JavaFX: abre o `index.html` da raiz numa janela e, para
imprimir, preenche uma cópia de `Escala de folgas 5x2.xlsx`.

```
cd desktop
./mvnw package
java -jar target/app/escala-5x2.jar
```

O teste que abre o programa de verdade precisa de tela:
`xvfb-run ./mvnw test -Dtest=ProgramaAbertoTest -Dprograma.saida=saida -Dprograma.etapa=1`
(depois `-Dprograma.etapa=2`).

A cada alteração, o workflow **Programa para Windows** gera e testa o programa e o instalador no
Windows.

### Publicar uma versão nova

1. Mude a versão em `desktop/pom.xml` (por exemplo, de `1.2.0` para `1.3.0`) e envie para o `main`.
2. No GitHub, abra **Actions > Programa para Windows > Run workflow**, deixe o branch `main`,
   marque **Publicar esta versão** e clique em **Run workflow**.
3. O workflow gera e testa o programa e, se tudo passar, cria a Release com o instalador e o
   `.zip`. Quem estiver com uma versão anterior vê o aviso na próxima vez que abrir o programa.

Se a versão do `pom.xml` já tiver sido publicada, o workflow para sem publicar nada.
