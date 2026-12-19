# PulseMP3

**Sua música. Seu ritmo. Sem internet, sem complicação.**

O **PulseMP3** é um reprodutor de música offline para Android, desenvolvido para quem quer ouvir sua coleção local com uma experiência simples, organizada e elegante. Encontre suas faixas, monte playlists, favorite músicas e continue ouvindo mesmo com a tela bloqueada — tudo diretamente no aparelho.

## ✨ Destaques

- 🎵 **Biblioteca local:** encontre músicas armazenadas no dispositivo, organizadas por faixas, artistas, álbuns e pastas.
- 🔎 **Busca inteligente:** pesquisa por título, artista e álbum, ignorando diferenças entre acentos e letras maiúsculas/minúsculas.
- 🧹 **Biblioteca mais limpa:** filtra arquivos com duração de até 1 minuto e 20 segundos para evitar áudios curtos e gravações de aplicativos de mensagem.
- ❤️ **Favoritos e playlists:** salve suas músicas preferidas e organize suas próprias listas.
- ▶️ **Reprodução em segundo plano:** continue ouvindo com controles na notificação e na tela de bloqueio.
- 🔀 **Controle da reprodução:** avançar, voltar, embaralhar, repetir e acompanhar o progresso da faixa.
- 🎚️ **Recursos extras:** equalizador do Android (quando suportado pelo aparelho) e timer de desligamento.
- 📱 **Offline de verdade:** a biblioteca e a reprodução usam os arquivos locais, sem exigir streaming.

## 🧰 Tecnologias e linguagens

O projeto é desenvolvido principalmente em **Kotlin**. Também utiliza linguagens de configuração e recursos nativos do ecossistema Android:

| Linguagem | Onde é utilizada |
|---|---|
| **Kotlin** | Código do aplicativo, interface Jetpack Compose, lógica, banco de dados e reprodução |
| **XML** | Manifesto Android e recursos visuais/ícones |
| **Kotlin DSL (`.gradle.kts`)** | Configuração dos projetos e dependências Gradle |
| **YAML** | Automação de compilação e CI/CD no GitHub Actions |
| **Properties** | Configurações do Gradle e do projeto |

### Bibliotecas e arquitetura

- Jetpack Compose e Material 3
- AndroidX Media3 (ExoPlayer e MediaSession)
- Room, DataStore e WorkManager
- ViewModel, StateFlow e arquitetura MVVM
- Coil para carregamento de capas

> O GitHub identifica automaticamente as linguagens com base nos arquivos do repositório. A lista acima documenta as linguagens e formatos realmente utilizados no projeto; ela não altera manualmente o gráfico automático de linguagens do GitHub.

## 📲 Requisitos

- Android 8.0 (API 26) ou superior
- Android SDK 35
- JDK 17
- Gradle 8.11.1

## 🛠️ Compilar o projeto

Com o Android SDK instalado e o Gradle 8.11.1 disponível:

```bash
gradle assembleDebug
```

O APK de depuração será gerado em:

```
app/build/outputs/apk/debug/app-debug.apk
```

O GitHub Actions executa os testes e a compilação automaticamente em pushes e pull requests. O APK é disponibilizado como artefato da execução. Tags no padrão `v*` são usadas para publicar uma release com o APK anexado.

## 📥 Instalar

1. Baixe o APK nos artefatos da execução do GitHub Actions.
2. Transfira o arquivo para o dispositivo Android.
3. Autorize a instalação, caso o Android solicite.
4. Abra o PulseMP3 e conceda acesso aos arquivos de áudio.

## 🚧 Estado do projeto

O PulseMP3 está em desenvolvimento ativo. A compatibilidade do equalizador depende do suporte oferecido pelo dispositivo Android, e testes adicionais em aparelhos físicos continuam importantes para validar a experiência em diferentes modelos.

## 🤝 Desenvolvimento

O desenvolvimento acontece na branch `dev`, com commits no padrão Conventional Commits. Consulte as [Issues](../../issues) e o [Pull Request](../../pull/1) para acompanhar o andamento.

## 📄 Licença

Distribuído sob a licença MIT. Consulte o arquivo [LICENSE](LICENSE).
