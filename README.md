# TCL Home (`TCL-Launcher`)

![Android TV](https://img.shields.io/badge/Android%20TV-API%2026%E2%80%9334-3DDC84?style=flat-square&logo=android&logoColor=white)
![Pure Java](https://img.shields.io/badge/Pure%20Java-Zero%20Dependencies-F89820?style=flat-square&logo=openjdk&logoColor=white)
![APK Size](https://img.shields.io/badge/APK-~42%20KB-38BDF8?style=flat-square)
![UI Style](https://img.shields.io/badge/UI-tvOS%20%2F%20Cinema-A5B4FC?style=flat-square)

Um launcher leve, rápido e sem anúncios para **Android TV / TCL**, escrito em **Java puro (zero dependências externas, sem Gradle)** com visual inspirado no **Apple TV (tvOS) / Cinema** e navegação otimizada para controle remoto.

![Preview do TCL Home na TV](docs/preview.png)

---

## Destaques

- **Visual Cinema / tvOS minimalista**
  - **Header limpo**: relógio grande e leve, temperatura atual (via [Open-Meteo](https://open-meteo.com/)) e data à esquerda; cápsula translúcida flutuante com apenas **HDMI**, **Painel** e **Ajustes** à direita.
  - **Fundo ambiente dinâmico**: brilho radial com transição suave (`cross-fade`) na cor de destaque do aplicativo focado + vinheta inferior e **4 temas** (`Obsidian`, `Midnight`, `AMOLED`, `Aurora`).
  - **Hero Spotlight**: selo de categoria colorido, título editorial, descrição do app e dica discreta de controle.
  - **Top Shelf de Favoritos**: cartões amplos (`16:9`), reflexo vítreo superior ao focar, sombra colorida (API 28+), centralização horizontal suave e título exibido apenas no item em foco.
  - **Grade "Todos os Aplicativos"**: 5 colunas com indicador discreto de favoritos e foco elevado (`translationZ`) sem sobreposição.
- **Desempenho real em TVs TCL**
  - APK final de ~42 KB, sem bibliotecas pesadas, sem anúncios e sem recomendações invasivas.
  - Carregamento de aplicativos, banners e ícones em **background (`ExecutorService`)**, evitando travamentos na inicialização ou durante atualizações da Play Store.
  - Atualização econômica da barra superior (sem recriar formatadores ou forçar relayout desnecessário).
- **Automação de Brilho Solar (TCL PQ SDK)**
  - Ajusta automaticamente a luz de fundo da TV TCL conforme o nascer e o pôr do sol locais (via reflexão no `TvSdkManagerImpl`, com fallback para o brilho padrão do Android).

---

## Controles do Controle Remoto

| Botão / Ação | Comportamento |
| :--- | :--- |
| **Direcional (D-pad)** | Navega entre barra superior, faixa de Favoritos e grade de Todos os Aplicativos |
| **OK (clique curto)** | Abre o aplicativo ou executa o botão focado |
| **OK (segurar) ou MENU** | Abre o menu de contexto do app: favoritar/remover, mover esquerda/direita nos favoritos, ocultar ou abrir detalhes/cache |
| **VOLTAR (`BACK`)** | Rola suavemente para o topo e devolve o foco ao primeiro favorito |
| **SETTINGS (engrenagem)** | Abre diretamente os Ajustes do Android TV |
| **Segurar OK em `Ajustes`** | Abre o **Painel Rápido** |

### Painel Rápido (`Painel`)
Centraliza os utilitários da TV sem poluir a tela inicial:
- Status de **Rede** (Wi-Fi / Cabo + IP local)
- **Otimizar RAM** (encerra processos em segundo plano e exibe a memória livre antes/depois)
- **Brilho Solar** (`Automático` / `Manual`)
- **Tema** (`Obsidian`, `Midnight`, `AMOLED`, `Aurora`)
- **Restaurar apps ocultos** e **Recarregar lista de apps**
- Atalho para **Ajustes da TV (Android)**

---

## Estrutura do Projeto

```text
TCL-Launcher/
├── AndroidManifest.xml                  # Permissões, HOME/LEANBACK_LAUNCHER e biblioteca TCL opcional
├── build.ps1                            # Compila recursos (aapt2), Java (javac), DEX (d8), alinha e assina o APK
├── deploy.ps1                           # Compila, envia via ADB, libera WRITE_SETTINGS e abre o launcher
├── restore-google-tv.ps1                # Restaura o launcher padrão do Google TV via ADB
├── res/drawable/                        # Ícones vetoriais e banner TV
└── src/com/gp/tcllauncher/
    └── MainActivity.java                # Launcher completo (UI, temas, clima, brilho solar, favoritos e apps)
```

---

## Pré-requisitos

- **Windows PowerShell**
- **JDK 11+** (ex.: Eclipse Adoptium JDK 17)
- **Android SDK** (`build-tools` 34.0.0+ e `platforms/android-34/android.jar`)
  - O `build.ps1` detecta automaticamente cópias locais na raiz do projeto (`build-tools\34.0.0` e `android-34\android.jar`) ou o SDK padrão em `%LOCALAPPDATA%\Android\Sdk`.
- **ADB** (`platform-tools/adb.exe`) com **Depuração USB / de rede** habilitada na TV.

---

## Como Compilar e Instalar na TV

### 1. Apenas compilar o APK
```powershell
.\build.ps1
```
O script valida todas as ferramentas antes de limpar `build/`, gera automaticamente uma chave `debug.keystore` local se ainda não existir e cria `build\TCLHome.apk`.

### 2. Compilar e instalar direto na TV via Wi-Fi/Cabo
```powershell
.\deploy.ps1 -TvIp "10.0.0.97:5555"
```
> Na primeira conexão, aceite o aviso **"Permitir depuração USB?"** na tela da TV.

### 3. Restaurar o Google TV original
```powershell
.\restore-google-tv.ps1 -TvIp "10.0.0.97:5555"
```

---

## Personalização Rápida

Em `src/com/gp/tcllauncher/MainActivity.java`:
- **Temas de fundo**: ajuste `THEME_NAMES` e `THEME_GRADIENTS`.
- **Cores de brilho ambiente por app**: adicione pacotes e cores hex em `APP_GLOW_COLORS`.
- **Favoritos iniciais padrão**: edite `DEFAULT_FAVORITE_HINTS`.
- **Níveis de brilho solar**: ajuste os valores de `targetBacklight` (`0`, `55`, `86`) em `applySunBrightnessIfEnabled()`.
