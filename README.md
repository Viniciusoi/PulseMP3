# PulseMP3

Player de música offline para Android, desenvolvido em Kotlin com Jetpack Compose e Material 3.

> **Estado:** início do projeto. A estrutura de compilação está preparada; os módulos funcionais serão entregues incrementalmente.

## Tecnologias
- Kotlin, Jetpack Compose e Material 3
- AndroidX Media3 (ExoPlayer e MediaSession)
- Room, DataStore e WorkManager
- MVVM; Hilt previsto para injeção de dependências
- Coil para carregamento de capas

## Funcionalidades planejadas
- [ ] Varredura da biblioteca local via MediaStore
- [ ] Músicas, álbuns, artistas, pastas, playlists e favoritos
- [ ] Busca sem acentos e sem distinção entre maiúsculas/minúsculas
- [ ] Reprodução em segundo plano, fila e controles de mídia
- [ ] Notificação, tela de bloqueio e seekbar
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
