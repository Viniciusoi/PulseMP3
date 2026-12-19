# PulseMP3

Player de música offline para Android, desenvolvido em Kotlin com Jetpack Compose e Material 3.

O PulseMP3 lê os arquivos de áudio locais do aparelho, organiza a biblioteca e reproduz as faixas com ExoPlayer e MediaSession.

## Recursos implementados

- Biblioteca local com Room e leitura do MediaStore.
- Sincronização manual e periódica com WorkManager, incluindo remoção de faixas que não existem mais.
- Navegação por músicas, artistas, álbuns e pastas.
- Busca em tempo real sem diferenciar acentos ou maiúsculas/minúsculas.
- Capas de álbum na biblioteca e nos metadados da sessão de mídia.
- Favoritos persistidos no banco local.
- Criação, exclusão e edição de playlists.
- ExoPlayer em MediaSessionService para reprodução em segundo plano.
- Fila de reprodução, anterior/próxima, shuffle e repetição (desligado/todas/uma).
- Notificação de mídia e integração com os controles do Android/tela de bloqueio.
- Seekbar com posição e duração, com retomada da última faixa e posição.
- Foco de áudio, pausa ao desconectar fones e wake lock local durante reprodução.
- Equalizador de áudio do Android com ativação/desativação quando suportado pelo aparelho.
- Timer de desligamento de 30 minutos, com cancelamento.
- Tema automático claro/escuro e cores dinâmicas em Android 12+.

**Ainda pendente:** testes de reprodução em aparelhos físicos/emuladores e ajustes de equalizador específicos por banda. O controle liga/desliga utiliza o efeito Equalizer disponibilizado pelo Android e depende do suporte do dispositivo.

## Tecnologias

- Kotlin 2.0.21 e Jetpack Compose / Material 3
- AndroidX Media3 (ExoPlayer e MediaSession)
- Room com KAPT, DataStore e WorkManager
- MVVM com ViewModel e StateFlow
- Coil para capas de álbum

## Requisitos

- Android 8.0 (API 26) ou superior
- JDK 17
- Gradle 8.11.1
- Android SDK 35

## Como compilar

Com o Android SDK instalado e o Gradle 8.11.1 disponível:

```bash
gradle assembleDebug
```

O APK será gerado em `app/build/outputs/apk/debug/app-debug.apk`.

O GitHub Actions compila o projeto em pushes e pull requests e publica o APK como artefato. Builds antigos da mesma branch são cancelados automaticamente para priorizar o commit mais recente. Tags no padrão `v*` geram um GitHub Release com o APK anexado.

## Instalação

1. Baixe `app-debug.apk` nos artefatos da execução do GitHub Actions.
2. Transfira o arquivo para o Android.
3. Autorize a instalação pelo navegador ou gerenciador de arquivos, se solicitado.
4. Abra o PulseMP3 e permita o acesso aos arquivos de áudio.

## Desenvolvimento

O trabalho é organizado na branch `dev`, com commits no padrão Conventional Commits. Consulte as [Issues](../../issues) e o [Pull Request](../../pull/1) para acompanhar o histórico.

## Licença

Distribuído sob a licença MIT. Consulte [LICENSE](LICENSE).
