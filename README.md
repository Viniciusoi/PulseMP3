# PulseMP3

Player de música offline para Android, desenvolvido em Kotlin com Jetpack Compose e Material 3.

> **Estado:** biblioteca local conectada ao Room/MediaStore e primeira integração de reprodução com Media3 implementada. A interface permite solicitar permissão de áudio, listar faixas e controlar uma fila básica. Notificação de mídia e controles de lockscreen são fornecidos pela MediaSessionService do Media3; a tela também apresenta seekbar com posição e duração.

## Tecnologias
- Kotlin, Jetpack Compose e Material 3
- AndroidX Media3 (ExoPlayer e MediaSession)
- Room, DataStore e WorkManager
- MVVM; Hilt previsto para injeção de dependências
- Coil para carregamento de capas

## Funcionalidades
- [x] Persistência local de faixas com Room
- [x] Leitura de arquivos de áudio via MediaStore
- [x] Atualização incremental baseada na data de modificação
- [x] Armazenamento do marcador da última varredura com DataStore
- [x] Worker de sincronização da biblioteca
- [x] Serviço de reprodução em segundo plano com MediaSessionService
- [x] ExoPlayer com fila de músicas e metadados
- [x] Controles básicos de reproduzir, pausar, anterior e próxima
- [x] Solicitação de permissão de leitura de áudio em tempo de execução
- [ ] Interface da biblioteca com músicas, álbuns, artistas e pastas
- [ ] Playlists e favoritos
- [ ] Busca sem acentos e sem distinção entre maiúsculas/minúsculas
- [x] Reprodução em segundo plano, fila e controles básicos de mídia
- [x] Notificação de mídia e controles de tela de bloqueio via MediaSessionService
- [x] Seekbar com posição atual, duração e busca por toque
- [ ] Equalizador e timer de desligamento
- [ ] Temas claro, escuro e automático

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

O GitHub Actions executa a compilação em pushes e pull requests e publica o APK como artefato. Tags no padrão `v*` geram um GitHub Release com o APK anexado.

## Como instalar o APK
1. Baixe `app-debug.apk` nos artefatos da execução do workflow ou na seção Releases.
2. Transfira o arquivo para o Android.
3. Autorize a instalação pelo navegador ou gerenciador de arquivos, se solicitado.
4. Abra o APK e conclua a instalação.

## Desenvolvimento
O trabalho ocorre na branch `dev`, com commits no padrão Conventional Commits. Consulte as [Issues](../../issues) para acompanhar os módulos pendentes.

## Licença
Distribuído sob a licença MIT. Consulte [LICENSE](LICENSE).
