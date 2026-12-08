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

Abra `index.html` no navegador (ou o programa para Windows, abaixo). Na primeira vez ele
abre vazio, com os passos para montar a primeira escala:

1. Confira a jornada e a data de início em **Configurações**.
2. Confira os horários da loja na aba **Horários**.
3. Cadastre os funcionários na aba **Funcionários**: nome, setor, sexo e data de admissão.
4. Volte para a aba **Escala**. A escala é montada sozinha, e o botão
   **Gerar planilha para imprimir** prepara a folha para imprimir.

Remover um funcionário, ou todos de uma vez, pede confirmação. Se ainda houver os
50 funcionários de exemplo de uma versão de teste (cadastrados com o antigo botão
"Carregar 50 funcionários de teste", que saiu), aparece um aviso com o botão para removê-los.

## Programa para Windows

A pasta `desktop/` transforma o aplicativo num programa Java para Windows. É o mesmo
`index.html`, aberto numa janela própria, sem navegador. A internet só é usada para ver se
há versão nova.

### Baixar e abrir

Quando houver uma versão publicada (veja [Publicar uma versão nova](#publicar-uma-versão-nova)),
ela fica na página **Releases** do repositório de downloads:

- **Escala-5x2-X.Y.Z-Instalador.exe**: instala com atalhos na área de trabalho e no menu
  Iniciar. Para atualizar, basta instalar a versão nova por cima; os dados continuam.
  O programa é instalado só para o usuário do Windows que abriu o instalador, na pasta dele
  (`%LOCALAPPDATA%`), então o Windows não pede permissão de administrador. Se o computador
  tiver mais de um usuário do Windows, cada um instala o seu.
- **Escala-5x2-X.Y.Z-Windows.zip**: sem instalar. Descompacte em qualquer pasta, abra a pasta
  `Escala 5x2` e dê dois cliques em **`Escala 5x2.exe`**.

O Java já vem dentro do programa, não é preciso instalar nada. Por isso o instalador é
grande (cerca de 110 MB) e leva alguns segundos para copiar os arquivos. Ele não baixa nada
da internet.

O programa não tem assinatura digital, então o Windows pode avisar "O Windows protegeu o
computador". Para abrir mesmo assim, clique em **Mais informações** e depois em
**Executar assim mesmo**.

Quem instalou uma versão de teste anterior a esta mudança (ela instalava em Arquivos de
Programas e pedia permissão de administrador) deve desinstalá-la antes, em **Configurações >
Aplicativos > Escala 5x2 > Desinstalar**. Os dados cadastrados não são apagados.

Cada alteração no código também gera o programa na aba **Actions** do GitHub, na execução
mais recente de **Programa para Windows**: arquivos **Escala-5x2-Windows** e
**Escala-5x2-Instalador** (o download pede login no GitHub e fica disponível por 90 dias).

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

Tudo o que é cadastrado (funcionários, horários, configurações) fica num arquivo só,
`%APPDATA%\Escala 5x2\escala-dados.json`, gravado sozinho a cada alteração. O quadro
**Dados e cópias de segurança**, na tela principal, mostra a pasta e a hora do último
salvamento.

- **Cópias automáticas**, na pasta `copias`: a primeira alteração de cada dia guarda como
  estavam os dados antes dela, e "Remover todos" e "Restaurar uma cópia" guardam uma cópia
  antes de mexer. Ficam as 30 mais recentes.
- **Salvar uma cópia em outro lugar**: grava os dados onde você escolher, como um pen drive
  ou outro computador.
- **Restaurar uma cópia**: volta os dados de uma cópia (automática ou salva em outro lugar).
- **Abrir a pasta dos dados**: abre a pasta no Explorer.
- A gravação é feita num arquivo temporário e trocada de uma vez, então uma queda de energia
  não deixa o arquivo pela metade. Se mesmo assim ele estiver estragado, o programa o guarda
  como `escala-dados.com-erro-....json` e abre vazio; as cópias continuam na pasta `copias`.

Por que um arquivo e não um banco de dados: os dados da escala são um documento só, pequeno
(algumas dezenas de KB mesmo com centenas de funcionários), lido inteiro ao abrir e gravado
inteiro a cada alteração, por uma pessoa de cada vez. Um arquivo JSON faz isso sem nenhuma
peça a mais, é o mesmo formato que a página usa no navegador e pode ser copiado para um pen
drive. Um banco de dados acrescentaria dependências e uma camada de conversão sem ganho para
esse uso.

### Aviso de versão nova

Ao abrir, o programa consulta em segundo plano a última Release do repositório de downloads
(`https://api.github.com/repos/<repositório>/releases/latest`). Se houver uma versão maior que
a dele, aparece no topo o aviso "Há uma versão nova do programa", com o botão
**Baixar a versão nova**, que abre a página da Release no navegador. Sem internet, com o
repositório privado ou com qualquer outro problema, o programa abre normalmente, sem aviso.

A versão do programa fica num lugar só, a tag `<version>` do `desktop/pom.xml`. Ela aparece
no título da janela e no quadro dos dados, e é a mesma usada no `.exe` e no instalador.

O repositório consultado é o `atualizacao.repositorio` do `desktop/pom.xml`
(hoje `NaRiLLy/escala-5x2`). Ele **precisa ser público** para quem usa o programa conseguir ver
e baixar as versões. Como este repositório é privado, há duas saídas:

- tornar este repositório público; ou
- criar um repositório público só para os downloads (por exemplo `escala-5x2-downloads`, com
  pelo menos um README) e, em **Settings > Secrets and variables > Actions** deste
  repositório, criar a variável `REPO_DOWNLOADS` com o nome dele (`dono/escala-5x2-downloads`)
  e o segredo `TOKEN_DOWNLOADS` com um token que possa criar Releases lá (fine-grained, com
  permissão *Contents: Read and write* só nesse repositório). O workflow passa a usar esse
  repositório tanto no programa quanto na publicação.

Também dá para apontar para um JSON simples em qualquer endereço, no formato
`{"versao": "1.2.0", "pagina": "https://..."}`, trocando `atualizacao.url` em
`desktop/src/main/filtrados/escala/versao.properties`.

### Publicar uma versão nova

1. Mude a versão em `desktop/pom.xml` (por exemplo de `1.1.0` para `1.2.0`) e envie para o
   GitHub.
2. Crie e envie a tag com a mesma versão, precedida de `v`:

   ```
   git tag v1.2.0
   git push origin v1.2.0
   ```

3. O workflow **Programa para Windows** gera e testa o programa e cria a Release `v1.2.0` com o
   instalador e o `.zip`. Se a tag não bater com a versão do `pom.xml`, ele para antes de
   publicar.

Quem estiver com uma versão anterior vê o aviso na próxima vez que abrir o programa.

### Gerar o programa no próprio computador

Com o Java 21 (JDK) instalado, dê dois cliques em `desktop\gerar-exe.bat`. O programa fica
em `desktop\target\programa\Escala 5x2`, com a versão do `pom.xml`.

### Para quem desenvolve

```
cd desktop
./mvnw package      # compila, roda os testes e gera target/app/escala-5x2.jar
java -jar target/app/escala-5x2.jar
```

- `escala.Aplicativo` abre o `index.html` num WebView do JavaFX e expõe `window.javaApp`.
- `escala.Ponte` recebe a escala montada pela página (`javaApp.exportar`), os dados a gravar
  (`javaApp.salvarDados`) e os botões de cópia de segurança e de atualização.
- `escala.Pastas` cuida do arquivo de dados e das cópias.
- `escala.Versao` e `escala.Atualizacao` leem a versão (de `versao.properties`, preenchido
  pelo Maven com a do `pom.xml`) e procuram a versão nova.
- `escala.PlanilhaEscala` preenche a planilha com o Apache POI.
- O `index.html` e a planilha entram no programa direto da raiz do repositório, sem cópia.
- `ProgramaAbertoTest` abre o programa de verdade, como na primeira vez (vazio, com o aviso
  de versão nova vindo de um servidor local), cadastra funcionários pela tela, gera a planilha,
  testa as confirmações e as cópias, e tira capturas de tela. A etapa 2 reabre e confere se os
  dados ficaram. Só roda quando pedido, porque precisa de tela:
  `xvfb-run ./mvnw test -Dtest=ProgramaAbertoTest -Dprograma.saida=saida -Dprograma.etapa=1`
  (depois `-Dprograma.etapa=2`).
