# Kronalis CPM Menu

Mod Fabric **só de cliente** (Minecraft 1.21.4) para o Customizable Player Models (CPM). Feito e testado em jogo com o CPM 0.6.27a.

## Features
- Menu de animações do CPM redesenhado: animações de "Properties" junto das animações normais.
- Listas e posições personalizáveis: arrastar animações entre listas, esconder, renomear título.
- Escolha de qual **animação** (não o SETUP/FINISH) cada toggle ativa, com prévia do modelo ao lado.
- Temas de cor, título personalizável e ícones.
- Tela de modelos personalizável (mover e redimensionar lista, prévia e botões).
- Botão **Abrir player_models** na tela de modelos.
- Reset, render e os outros ajustes originais continuam disponíveis; dá para voltar ao menu original.

## Instalar
Coloque `releases/kronalis-cpm-menu-1.0.0.jar` na pasta `mods`, junto do Fabric Loader e do CPM.

## Estrutura
- `src/com/kronalis/cpmmenu/` - telas, temas, layout e edição
- `src/com/kronalis/cpmmenu/mixin/` - pontos de encaixe nas telas do CPM
- `res/` - `fabric.mod.json`, mixins e ícone
- `test/T.java` - teste que desenha os menus fora do jogo

## Compilar
Não usa Gradle: compila com `javac` (Java 21) contra o código-fonte do CPM. Veja `build.sh`.
O CPM não vai junto; baixe o código dele (tom5454/CustomPlayerModels).

## Como mexer
- Novo botão na tela de modelos: `KModels.java`.
- Menu de animações: `KMenu.java`; modo de edição: `Editor.java`.
- O que é salvo entre sessões: `Layout.java`; cores: `Theme.java`.
- Os mixins usam `"required": false`, então uma versão diferente do CPM não derruba o jogo, mas pode desligar partes do menu.
