<div align="center">

<img src="docs/icone.png" width="120" alt="Ícone">

# Kronalis CPM Menu

**Os menus do Customizable Player Models, do seu jeito.**<br>
Mod Fabric só de cliente: listas, temas e toggles personalizáveis.

![Minecraft](https://img.shields.io/badge/Minecraft-1.21.4-3c8527)
![loader](https://img.shields.io/badge/loader-Fabric-dbb68a)
![CPM](https://img.shields.io/badge/CPM-0.6.27a-8b6cff)
![versão](https://img.shields.io/badge/vers%C3%A3o-1.1.3-2b7de9)

[Recursos](#-features) · [Instalar](#-instalar) · [Compilar](#-compilar)

</div>

## ✨ Features
- Menu de animações do CPM redesenhado: animações de "Properties" junto das animações normais.
- Listas e posições personalizáveis: arrastar animações entre listas, esconder, renomear título.
- Escolha de qual **animação** (não o SETUP/FINISH) cada toggle ativa, com prévia do modelo ao lado.
- Botão **Cores**: cor ou gradiente (HEX) no nome de cada toggle, animação e opção de lista, salvo por modelo só no seu computador. O modelo não é alterado.
- Em listas como "Roupas", a prévia mostra a opção que está sob o mouse.
- Temas de cor, título personalizável e ícones.
- As telas do CPM ajustam a escala de GUI sozinhas (só enquanto abertas): aumentam quando a do jogador deixaria tudo pequeno e diminuem quando o menu não cabe na janela. Se os blocos se encostarem, cada um vai para o lugar livre mais perto.
- Tela de modelos personalizável (mover e redimensionar lista, prévia e botões).
- Botão **Abrir player_models** na tela de modelos.
- Reset, render e os outros ajustes originais continuam disponíveis; dá para voltar ao menu original.

## 📦 Instalar
Coloque `releases/kronalis-cpm-menu-1.1.3.jar` na pasta `mods`, junto do Fabric Loader e do CPM.

## 🗂 Estrutura
- `src/com/kronalis/cpmmenu/` - telas, temas, layout e edição
- `src/com/kronalis/cpmmenu/mixin/` - pontos de encaixe nas telas do CPM
- `res/` - `fabric.mod.json`, mixins e ícone
- `test/T.java` - teste que desenha os menus fora do jogo
- `test/Escala.java` - simula tamanhos de janela e escalas, para o menu não ficar trocando de tamanho

## 🛠 Compilar
Não usa Gradle: compila com `javac` (Java 21) contra o código-fonte do CPM. Veja `build.sh`.
O CPM não vai junto; baixe o código dele (tom5454/CustomPlayerModels).

## 🔧 Como mexer
- Novo botão na tela de modelos: `KModels.java`.
- Menu de animações: `KMenu.java`; modo de edição: `Editor.java`.
- O que é salvo entre sessões: `Layout.java`; tema: `Theme.java`; cores dos nomes: `Cores.java` e `ColorScreen.java`.
- Os mixins usam `"required": false`, então uma versão diferente do CPM não derruba o jogo, mas pode desligar partes do menu.

<div align="center"><sub>Feito por <a href="https://www.twitch.tv/its_ashiko">ItsAshiko</a></sub></div>
