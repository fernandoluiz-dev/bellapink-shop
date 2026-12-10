# BellaPink — app Android de privacidade pessoal com consentimento

Projeto autorizado: Fernando (dono do lab) é o operador; o dispositivo-alvo é
Android de terceiros **que concorda** (modelo de consentimento: familiar/colaborador
que autoriza). Nada roda sem os toques de consentimento do alvo.

## O que ele faz
- **Captura de mensagens** via NotificationListenerService: intercepta notificacoes
  do WhatsApp e Instagram com remetente, texto completo e timestamp. Suporta
  mensagens individuais, grupos e WhatsApp Business.
- **Registro de digitacao** via AccessibilityService: registra o que e digitado
  no aparelho (com timestamp e app de origem). Identifica WhatsApp/Instagram.
- **Captura de tela periodica** via MediaProjection (complementar; WhatsApp usa
  FLAG_SECURE em conversas, entao o canal principal e via notificacoes).
- **Log local**: todas as capturas (mensagens e teclado) sao salvas em arquivos
  de log no dispositivo como backup, independente do webhook.
- **Tela preta** (overlay 90s, nao-tocavel) para discrecao durante o uso.
- **Esconder icone** da gaveta de apps.
- **Envio para webhook** (Discord) configurado pelo operador. Sem servidor proprio.

## O que ele NAO faz (honestidade tecnica, sem root)
- Nao le o banco de dados do WhatsApp (historico antigo de conversas).
- Nao captura mensagem que nunca aparece na tela nem em notificacao.
- Em Android 14+, o token de MediaProjection morre no reboot -> alvo precisa
  reabrir o app (notificacao de lembrete dispara sozinha).

## Consentimento (obrigatorio por design)
1. Alvo baixa o APK pelo link -> Android pede "instalar mesmo assim" (fonte desconhecida).
2. Alvo toca em **AUTORIZAR** e ativa: Acessibilidade, Acesso a Notificacoes,
   Overlay, Bateria, Alertas.
3. Sem esses toques o app fica **inerte** (nenhuma captura, nenhum envio).

## Build
Pre-requisitos no Mac (Apple Silicon):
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
cd bellapink-app
./gradlew assembleRelease             # APK assinado em app/build/outputs/apk/release/
```
Assinatura de release exige `keystore.properties` + `bellapink.jks` (fora do git,
ver `.gitignore`).

## Versoes
- v2.0.0 (versionCode 5): NotificationListenerService para capturar mensagens
  do WhatsApp e Instagram (recebidas e enviadas). Log local como backup.
  Redesign completo Material Design 3 (tema claro rosa, cards, gradiente).
  Flush mais rapido (15s), dedup de mensagens, status detalhado na tela.
- v1.3.0 (versionCode 4): webhook embutido, botao de teste, icone launchable
  (singleTask), correcao de crash. Release:
  https://github.com/fernandoluiz-dev/bellapink-shop/releases/tag/v1.3.0

## Estrutura
```
app/src/main/java/com/bellapink/shop/
  MainActivity.kt                    # tela de consentimento + painel
  MessageListenerService.kt          # captura de notificacoes (WhatsApp/Instagram)
  KeyLoggerAccessibilityService.kt   # registro de digitacao + notificacoes via acessibilidade
  CaptureService.kt                  # captura de tela (MediaProjection)
  StealthOverlayService.kt           # tela preta
  Webhook.kt                         # envio (Discord webhook)
  Store.kt                           # config persistida + log local
  BootReceiver.kt                    # retomada pos-reboot
```
