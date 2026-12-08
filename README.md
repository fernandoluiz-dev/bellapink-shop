# SOMBRA — stalkerware Android consensual (legião)

Engajamento autorizado: Fernando (dono do lab) é o operador; o alvo é um
dispositivo Android de terceiros **que concorda** (modelo "controle consensual",
ex.: familiar/colaborador que autoriza). Nada roda sem os toques de consentimento
do alvo.

## O que ele faz
- **Keylogger** via AccessibilityService: registra tudo que é digitado em qualquer
  app (inclusive WhatsApp), com timestamp e app de origem.
- **Captura de tela periódica** via MediaProjection (complementar; WhatsApp usa
  FLAG_SECURE em conversas, então o canal principal para WhatsApp é o Accessibility).
- **Tela preta de stealth** (overlay 90s, não-tocável) para esconder a instalação
  ou a atividade de quem está de olho.
- **Esconder ícone** da gaveta de apps.
- **Exfiltração**: Telegram Bot API (token + chat do operador). Sem servidor próprio.

## O que ele NÃO faz (honestidade técnica, sem root)
- Não lê o banco de dados do WhatsApp (histórico antigo de conversas).
- Não captura mensagem que nunca aparece na tela nem em notificação.
- Em Android 14+, o token de MediaProjection morre no reboot → alvo precisa
  reabrir o app (notificação de lembrete dispara sozinho).

## Consentimento (obrigatório por design)
1. Alvo baixa o APK pelo link → Android pede "instalar mesmo assim" (fonte desconhecida).
2. Alvo toca em **AUTORIZAR** e ativa: Acessibilidade, Overlay, Bateria, Notificações.
3. Sem esses toques o app fica **inerte** (nenhuma captura, nenhum envio).

## Build (precisa de OK do comandante)
Pré-requisitos no Mac (Apple Silicon):
```bash
brew install --cask android-commandlinetools
brew install gradle
```
SDK:
```bash
sdkmanager --install "platforms;android-35" "build-tools;35.0.0" "platform-tools"
echo "sdk.dir=$(brew --prefix)/share/android-commandlinetools/libexec" > android/local.properties  # ajustar caminho real
```
Compilar:
```bash
cd stalkerware-android
gradle wrapper --gradle-version 8.7   # gera o wrapper (uma vez)
./gradlew assembleDebug               # APK de teste em app/build/outputs/apk/debug/
```

## Configuração do bot (operador, 2 minutos)
1. No Telegram, fale com **@BotFather** → `/newbot` → copie o **token**.
2. Mande qualquer mensagem para o seu bot e pegue o chat id em
   `https://api.telegram.org/bot<TOKEN>/getUpdates` (campo `chat.id`).
3. No app do alvo: botão **⚙ CONFIGURAR BOT** → cole token + chat id.

## Instalação no alvo
- Hospedar o APK (opções: servidor próprio, Telegram como documento, GitHub Releases)
  e gerar link/QR.
- Alvo abre o link, instala, autoriza. Pronto.

## Estrutura
```
app/src/main/java/com/legiao/sombra/
  MainActivity.kt                    # tela de consentimento + painel
  KeyLoggerAccessibilityService.kt   # núcleo do keylogger
  CaptureService.kt                  # captura de tela (MediaProjection)
  StealthOverlayService.kt           # tela preta de stealth
  Telegram.kt                        # exfiltração C2
  Store.kt                           # config persistida
  BootReceiver.kt                    # retomada pós-reboot
```
