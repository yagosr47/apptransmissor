# AppTransmissor

Aplicativo Android / Google TV (Kotlin + Jetpack Compose) para streaming de mídia com
**transmissão direta de URL do celular para a TV** — sem espelhamento de tela.

O celular envia **apenas** a URL direta do vídeo, o timestamp exato, o idioma do áudio e a
legenda selecionada. A TV baixa e reproduz o vídeo direto da fonte, na maior resolução
disponível (1080p/4K), e o celular vira um controle remoto sincronizado.

---

## 1. Arquitetura e estrutura de pastas

```
apptransmissor/
├── settings.gradle.kts              # repositórios (google + mavenCentral)
├── build.gradle.kts                 # plugins (versões em libs.versions.toml)
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml           # TODAS as dependências e versões exatas
│   └── wrapper/gradle-wrapper.properties
├── keystore.properties.example      # modelo de assinatura do release
└── app/
    ├── build.gradle.kts             # minSdk 26, compileSdk 36, signing, R8
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml          # leanback, banner, permissões mínimas
        │   ├── assets/subtitles/*.vtt       # legendas .vtt (asset:///)
        │   ├── res/                         # temas, cores, ícone adaptativo, banner 320x180
        │   └── java/com/apptransmissor/app/
        │       ├── AppTransmissorApplication.kt
        │       ├── MainActivity.kt          # Activity única; detecta TV x celular
        │       ├── ServiceLocator.kt        # receptor (TV) / transmissor (celular)
        │       ├── core/
        │       │   ├── device/DevicePosture.kt          # UiModeManager.UI_MODE_TYPE_TELEVISION
        │       │   ├── ui/theme/{PhoneTheme,TvTheme}.kt # material3 mobile e androidx.tv.material3
        │       │   ├── ui/focus/TvFocusModifiers.kt     # escala + borda de foco (D-Pad)
        │       │   └── ui/focus/TvVirtualCursor.kt      # cursor virtual (bolinha) da TV
        │       │   └── util/Formatters.kt
        │       ├── data/
        │       │   ├── model/MediaModels.kt
        │       │   └── repository/MediaRepository.kt   # fachada do catálogo embutido
        │       ├── content/                            # sistema de extensões/provedores
        │       │   ├── provider/{ContentProvider,ProviderRegistry,BuiltInCatalogProvider}.kt
        │       │   ├── extension/{ExtensionModels,ExtensionStore,ExtensionLoader,RemoteCatalogProvider}.kt
        │       │   └── CatalogRepository.kt            # agrega provedor embutido + extensões
        │       ├── playback/
        │       │   ├── VideoQuality.kt                  # Auto/4K/1080p/720p/480p
        │       │   ├── PlaybackState.kt
        │       │   └── ExoPlayerPlaybackController.kt   # Media3 + seleção de trilhas
        │       ├── transmit/
        │       │   ├── protocol/Messages.kt             # JSON do protocolo
        │       │   ├── DeviceDiscovery.kt               # Cast (MediaRouter) + NSD
        │       │   ├── Transmitter.kt                   # fachada de envio
        │       │   ├── PlayRequest.kt
        │       │   ├── client/LocalRemoteClient.kt      # WebSocket do celular
        │       │   └── server/{TvReceiver,LocalWebSocketServer,TvAdvertiser,TvPlaybackOrchestrator}.kt
        │       ├── cast/{CastTransport,CastOptionsProviderImpl}.kt
        │       └── ui/
        │           ├── AppRoot.kt
        │           ├── common/PosterImage.kt
        │           ├── phone/  (PhoneApp, Home, Catalog, Detail, Player, Cast, Settings)
        │           └── tv/     (TvApp, TvHomeScreen, TvDetailScreen, TvPlayerScreen)
        └── test/ ...                                  # testes unitários
```

---

## 2. As 5 etapas, e onde cada uma está

### Passo 1 — Projeto multiplataforma e detecção de dispositivo
- **Kotlin + Compose**, com `androidx.tv.material3` para a TV.
- Detecção automática em `core/device/DevicePosture.kt`:
  `UiModeManager.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION`, com fallback
  por `PackageManager.FEATURE_LEANBACK` + ausência de `FEATURE_TOUCHSCREEN`.
- `AndroidManifest.xml`: `android.software.leanback` com `required="false"`,
  `android:banner="@drawable/tv_banner"` e `android:logo`, além dos intent-filters
  `LAUNCHER` (celular) e `LEANBACK_LAUNCHER` (Google TV/TCL).
- `MainActivity` aplica a interface certa (`AppRoot`) e trava a orientação da TV.

### Passo 2 — Interfaces separadas e adaptadas
- **TV** (`ui/tv/`): travada em `SCREEN_ORIENTATION_LANDSCAPE`, navegação 100% por D-Pad,
  foco com `Modifier.tvFocus()` (escala + borda) em todos os cards/botões,
  `FocusRequester` para foco inicial, sem nenhum elemento que exija toque.
- **Celular** (`ui/phone/`): layout de toque com `NavigationBar` inferior, player que
  rotaciona automaticamente para landscape (`SCREEN_ORIENTATION_SENSOR_LANDSCAPE`).

#### Cursor virtual da TV (estilo "mouse")

Como o controle remoto não tem touchscreen, `core/ui/focus/TvVirtualCursor.kt` desenha uma
**bolinha** na tela que as setas do D-pad movem livremente, como o cursor do app Downloader:

- **Setas** movem a bolinha (passo proporcional ao tamanho da tela);
- **OK / Enter** clica no elemento clicável sob a bolinha;
- **Menu** liga/desliga o cursor (para quem preferir o foco direto do D-Pad);
- o **foco visual** (escala + borda) acompanha a bolinha, e ao chegar perto da borda a
  lista **rola** naquela direção.

A integração é declarativa: `TvApp` envolve a UI com `TvCursorHost` e cada elemento
clicável usa `Modifier.tvCursorTarget { ... }` (home, detalhe e player).

#### Player da TV (auto-hide, seek com prévia)

O `ui/tv/TvPlayerScreen.kt` desenha a interface por cima do `PlayerView` do Media3:

- **Auto-hide**: a barra superior (botão Voltar + título) e os comandos inferiores
  aparecem ao abrir e **se escondem sozinhos após 4 s** sem uso. Qualquer tecla do
  D-pad ou clique (a bolinha do cursor) os faz voltar.
- **Barra de progresso**: ←/→ escolhem o tempo **sem alterar a reprodução**; o tempo
  exibido mostra o valor escolhido e o seek só é aplicado ao apertar **OK/Enter**.
  Um segundo `ExoPlayer` mudo (`res/layout/tv_preview_player.xml`, `texture_view`)
  exibe a **prévia da cena** do instante escolhido antes de confirmar.
- **Comandos**: Voltar, −10 s, Play/Pausar, +10 s, Qualidade, Áudio e Legenda —
  com ícone + rótulo e realce de foco claro. Nenhuma informação técnica
  (frame/pts/resolução) é exibida.
- **Saída**: sair do player (Voltar) **para a reprodução** (`stop()`); sair do app
  (`MainActivity.onStop`) **pausa e encerra o som**, para continuar depois.

#### Busca e "Minha lista"

A Home (TV e celular) tem um campo de **busca** que filtra o catálogo por título e gênero
em tempo real (`CatalogRepository.filter`), e uma faixa **Minha lista** com os itens
favoritados. O favoritar fica na tela de detalhe (botão na TV, ícone de estrela no TopAppBar
do celular) e é persistido no aparelho por `FavoritesRepository` (SharedPreferences), então
a lista sobrevive a reinicializações.

### Passo 3 — Player de alta performance (Media3/ExoPlayer)
- `playback/ExoPlayerPlaybackController.kt`: HLS (`.m3u8`), DASH (`.mpd`) e MP4,
  1080p/4K (sem teto no modo Auto).
- Seletor manual de qualidade (Auto/4K/1080p/720p/480p) via `TrackSelectionParameters`.
- Troca de faixa de áudio por idioma (`setPreferredAudioLanguage`) ou por faixa
  (`TrackSelectionOverride`).
- Legendas `.srt`/`.vtt` anexadas ao `MediaItem` e selecionadas por idioma
  (`setPreferredTextLanguage` + `setSelectTextByDefault`) ou desligadas
  (`setTrackTypeDisabled(TRACK_TYPE_TEXT, true)`).

### Passo 4 — Conexão celular ↔ TV (somente transmissão direta)
- **Descoberta**: Google Cast SDK/MediaRouter (Chromecast integrado das TVs TCL) **e**
  NSD/mDNS para o receptor local (`_apptransmissor._tcp.`).
- **Receptor na TV**: `TvReceiver` sobe um WebSocket (`ws://0.0.0.0:8888`) + anúncio NSD.
- **Regra de qualidade**: o payload é somente
  `{url, mimeType, title, positionMs, audioLanguage, subtitleLanguage, qualityHeight}`.
  **Nunca** é enviada imagem de tela. A TV baixa o vídeo direto da fonte em 1080p/4K;
  a tela do celular pode ser bloqueada sem cortar a transmissão.
- **Controle remoto**: `PhoneCastScreen` envia Play/Pause, ±10s, volume, qualidade e
  próximo episódio; a TV devolve o estado (`RemoteEvent.State`) para sincronizar a UI.

### Passo 5 — Instaladores (.APK)
- Gradle/AGP configurados, `minSdk 26` (Android 8.0+), `compileSdk 36`, R8 + shrink de
  recursos, permissões mínimas (`INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`).
- Assinatura de release via `keystore.properties` (ou fallback para o keystore de debug).

---

## 3. Dependências exatas

| Biblioteca | Versão |
|---|---|
| Android Gradle Plugin | 8.13.2 |
| Gradle | 8.13 |
| Kotlin | 2.2.21 |
| Compose BOM | 2026.04.01 |
| activity-compose | 1.13.0 |
| navigation-compose | 2.8.9 |
| core-ktx | 1.16.0 |
| lifecycle | 2.9.4 |
| **androidx.tv:tv-material** | **1.1.0** |
| **androidx.tv:tv-foundation** | **1.0.0** |
| **androidx.media3** (exoplayer, hls, dash, smoothstreaming, ui) | **1.11.1** |
| play-services-cast-framework | 22.3.1 |
| androidx.mediarouter | 1.8.0-beta01 |
| org.java-websocket:Java-WebSocket | 1.6.0 |
| io.coil-kt:coil-compose | 2.7.0 |
| kotlinx-coroutines-android | 1.9.0 |

> **Compatibilidade:** as versões acima são as estáveis atuais do Google Maven/Maven
> Central. Se o Android Studio sinalizar exigência de `compileSdk` maior para alguma
> biblioteca AndroidX, suba `compileSdk`/`targetSdk` em `app/build.gradle.kts` (e o AGP,
> se necessário) — as APIs usadas aqui não mudam.

---

## 4. Como compilar

Requisitos: JDK 17, Android SDK (plataforma 36, build-tools 35.0.0).

```bash
# 1. (Opcional) gerar o wrapper
gradle wrapper --gradle-version 8.13

# 2. Debug
./gradlew :app:assembleDebug

# 3. Release (assinado)
./gradlew :app:assembleRelease
```

APKs gerados em `app/build/outputs/apk/debug/` e `app/build/outputs/apk/release/`.

### Assinar o release de verdade

```bash
keytool -genkey -v -keystore apptransmissor-release.keystore \
  -alias apptransmissor -keyalg RSA -keysize 2048 -validity 10000

cp keystore.properties.example keystore.properties
# preencha STORE_FILE/STORE_PASSWORD/KEY_ALIAS/KEY_PASSWORD
```

Sem `keystore.properties`, o `assembleRelease` usa o keystore de debug (só para validação).

### Testes

```bash
./gradlew :app:testDebugUnitTest
```

---

## 5. Como testar o fluxo celular → TV

1. Instale o app no **celular** e na **TV TCL (Google TV)**.
2. Abra o app na TV: ela entra em modo receptor (WebSocket/NSD) e mostra
   "Receptor ativo nesta TV", junto com o **IP da TV** (ex.: `192.168.0.10`).
3. No celular, abra a tela de um vídeo (detalhe) — lá ficam dois botões:
   - **Transmitir** — manda a URL da fonte para a TV (a TV baixa direto, 1080p/4K);
   - **Baixar e transmitir** — o celular baixa o arquivo e o serve para a TV.
4. Escolha a TV na lista. Se ela não aparecer (mDNS bloqueado pelo roteador), use
   **Adicionar TV pelo IP** na aba **Transmitir** e digite o IP mostrado na TV.
5. **Enviar vídeo do celular** — na aba **Transmitir**, o botão abre o seletor de
   arquivos (`vídeo/*`); o app copia o arquivo para a pasta servida, **deixa o MP4 em
   “fast start”** (o `moov` vai para o início do arquivo, sem transcodificar) e
   transmite para a TV em `http://<ip-do-celular>:8899/...`. Mesmo limite de 5 horas
   e mesma regra de não transcodificar.
6. A TV abre o player sozinha e reproduz; o celular vira o controle remoto
   (play/pause, ±10 s, volume, qualidade, próximo episódio).
7. Bloqueie a tela do celular: a TV continua reproduzindo (não há espelhamento).

O “fast start” é o que evita a **tela preta** em vídeos gravados no celular: quando o
`moov` (o índice de mídia) fica no fim do arquivo, um player que baixa por HTTP
precisa ler o arquivo inteiro antes de exibir o primeiro quadro. O app reescreve o
`moov` no início, corrigindo os offsets de chunk (`stco`/`co64`) — os dados de
áudio/vídeo são copiados byte a byte, sem perda de qualidade
(`media/local/Mp4FastStart.kt`).

> Se a TV mostrar **“Falha na reprodução: …”** em vez do vídeo, o problema é a fonte
> (URL inacessível da TV, mimeType errado ou rede bloqueada) — não o envio. O erro
> aparece na tela em vez de deixar só o preto; se a fonte ficar abrindo por mais de
> 12 s, a TV também mostra “Carregando o vídeo…”. O celular mostra o endereço exato que
> enviou e se a TV chegou a baixar o arquivo.

### Baixar e transmitir (modo offline)

Para fontes que a TV não alcança (ou quando você quer assistir sem depender da
fonte), o celular baixa o **arquivo direto** e o serve em `http://<ip-do-celular>:8899/`:

- **Sem transcodificação** — o arquivo vai para a TV exatamente como baixado, na
  qualidade máxima da fonte (1080p/4K);
- **Limite de 5 horas por vídeo** (`DownloadLimits.MAX_DURATION_MS`) e rede de
  segurança de 20 GB por arquivo;
- apenas arquivos progressivos (MP4/MKV/WebM…); **HLS/DASH não** entram nesse modo
  (precisariam de um fluxo de remux);
- o servidor local (`media/local/LocalMediaServer.kt`) suporta `Range`, então o
  seek do player da TV funciona;
- os arquivos ficam em `filesDir/downloads` (não pedem permissão de armazenamento).

---

## 6. Sistema de extensões e provedores de conteúdo

A Home deixou de usar um catálogo fixo e passou a agregar **provedores de conteúdo**
(`content/provider`):

- `ContentProvider` — contrato: `id`, `name` e `suspend fun categories()`.
- `ProviderRegistry` — registra os provedores ativos.
- `BuiltInCatalogProvider` — catálogo embutido com as quatro faixas **Filmes, Séries,
  Animes e Doramas** (as duas últimas usam fluxos públicos de teste, só para demonstrar
  o layout).
- `CatalogRepository` — fonte única da Home: concatena o provedor embutido e as extensões
  ativadas, expondo `StateFlow<State>` (categorias, extensões, carregamento).
- `RemoteCatalogProvider` — adapta uma extensão (URL de um catálogo JSON) ao contrato
  `ContentProvider`.

### Ativando um provedor externo

Na aba **Extensões** (na TV e no celular), cole a URL de um manifesto/catálogo JSON e
toque em **Adicionar e ativar**. O app baixa o JSON, valida e passa a exibir o conteúdo
na Home. A extensão fica salva no aparelho (ative/desative/remova quando quiser).

**A URL é usada exatamente como colada** — o app não acrescenta `/catalog.json`,
`/manifest.json` ou qualquer outro caminho. Por isso o erro `HTTP 404` quase sempre
indica que o endereço colado não é o arquivo JSON (por exemplo, a **página** do
repositório no GitHub em vez do arquivo cru). Se você colar um link `github.com/.../blob/...`,
o app converte automaticamente para `raw.githubusercontent.com`.

**Padrão Stremio (`manifest.json`)** — se o JSON tiver `catalogs`, o app reconhece como
um addon Stremio e monta uma faixa para cada entrada buscando `catalog/{tipo}/{id}.json`
na mesma origem (ex.: `https://v3-cinemeta.strem.io/manifest.json`,
`https://anime-kitsu.strem.fun/manifest.json`). Capas, títulos, ano e gênero aparecem na
Home. **Atenção:** esses dois addons são catálogos de *metadados* — não fornecem fontes de
vídeo. Os itens aparecem na Home, mas o botão de reprodução fica como **“Sem fonte
disponível”** até você combinar com um addon que entregue streams.

Formato aceito — manifesto com catálogo embutido, ou catálogo direto (`categories` ou
`items` solto). Cada item aceita `id`, `title`, `description`, `posterUrl`, `backdropUrl`,
`genre`, `year`, `rating`, `isSeries`, `sources`, `subtitles`, `episodes` e `durationMs`:

```json
{
  "id": "exemplo",
  "name": "Provedor de Exemplo",
  "catalogUrl": "https://exemplo.com/catalogo.json",
  "posterBase": "https://exemplo.com/imagens/",
  "categories": [
    {
      "id": "animes",
      "title": "Animes",
      "items": [
        {
          "id": "a1",
          "title": "Título",
          "description": "…",
          "posterUrl": "capa.jpg",
          "genre": "Animação",
          "year": 2024,
          "rating": "12",
          "isSeries": true,
          "sources": [ { "url": "https://…/video.m3u8", "mimeType": "application/x-mpegURL", "label": "1080p" } ],
          "subtitles": [ { "url": "leg.vtt", "language": "pt-BR", "label": "Português", "mimeType": "text/vtt" } ],
          "episodes": [
            { "id": "a1e1", "number": 1, "title": "Episódio 1",
              "sources": [ { "url": "https://…/e1.m3u8" } ] }
          ]
        }
      ]
    }
  ]
}
```

Se `catalogUrl` for omitido, o próprio JSON é tratado como catálogo. O `mimeType` das
fontes é opcional (deduzido de `.m3u8`/`.mpd`/`.mp4`) e `posterBase` resolve URLs
relativas de capa.

Um modelo pronto para editar está em [`extensions/modelo.json`](extensions/modelo.json):
hospede o JSON (por exemplo, no GitHub/Gist) e cole a URL na aba **Extensões**.

### Extensão de exemplo (funcional)

[`extensions/exemplo.json`](extensions/exemplo.json) é uma extensão **pronta e funcional**, com
os mesmos fluxos públicos de teste do catálogo embutido (Big Buck Bunny em HLS/DASH/4K/MP4,
Sintel e Tears of Steel) e uma série de dois episódios. Depois que o arquivo está na `main`,
ele pode ser colado direto na aba **Extensões**:

```
https://raw.githubusercontent.com/yagosr47/apptransmissor/main/extensions/exemplo.json
```

Para hospedar a sua: GitHub (arquivo no repositório → *Raw*), Gist, Vercel/Netlify ou
qualquer CDN que devolva o JSON com `Content-Type: application/json`.

> **Aviso:** só use catálogos de fontes que você tem direito de reproduzir. O app não
> embute e não indica provedores de conteúdo de terceiros justamente por política/ToS.

> **Sobre fontes específicas (ex.: "Anime Fire"):** o app **não** embute links de sites
> de terceiros. O catálogo externo precisa ser fornecido como JSON (formato acima) e é
> ativado pela aba **Extensões**. Assim o app permanece neutro em relação à fonte, e a
> responsabilidade sobre o conteúdo exibido é da fonte que você configurar. O formato
> acima é aberto: qualquer pessoa pode publicar um manifesto e compartilhar a URL.

## 7. CI/CD — GitHub Actions

O workflow em `.github/workflows/build.yml` compila o **app-debug.apk** e publica na aba
**Releases** automaticamente:

- **Gatilho:** `push` na branch `main` (ou disparo manual em *Actions → Run workflow*).
- **Passos:** JDK 17 (temurin) → Gradle 8.13 → `gradle :app:testDebugUnitTest` →
  `gradle :app:assembleDebug` → publica/atualiza a release de tag `latest` com o
  `app-debug.apk` (~27 MB).
- **SDK:** a imagem `ubuntu-latest` do GitHub Actions já inclui o Android SDK (plataforma 36,
  build-tools e platform-tools), então não há etapa de instalação do SDK.
- **Link estável do APK:**
  `https://github.com/yagosr47/apptransmissor/releases/latest/download/app-debug.apk`

A página `site/` usa esse link, então o fluxo é: push na `main` → Actions gera e publica o
APK → você baixa na TV pelo navegador/Downloader.

### Atualizações (versionCode e verificador no app)

- **`versionCode` automático:** no CI o `app/build.gradle.kts` usa o número da execução do
  GitHub Actions (`GITHUB_RUN_NUMBER`), sempre crescente. Cada release, portanto, pode ser
  **instalada por cima da anterior** como atualização (sem desinstalar, mantendo favoritos,
  extensões e lista). Localmente o `versionCode` é `1` (ou o valor de `-PversionCode=<n>`).
- **Verificador de atualização:** a aba **Atualizar** na TV (e em *Ajustes* no celular)
  consulta `UpdateChecker` (API de releases do GitHub), mostra a versão instalada e a
  última publicada e, se você quiser, **baixa o APK e abre o instalador do sistema**.
  O sistema sempre pede confirmação; nada é instalado sozinho.
- **Permissão extra:** `REQUEST_INSTALL_PACKAGES` (normal, sem prompt de runtime) é usada
  apenas para abrir o instalador com o APK baixado. As demais continuam mínimas
  (`INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`).
- O **link estável** continua o mesmo (`releases/latest/download/app-debug.apk`), então
  dá para atualizar também pelo navegador da TV, se preferir.

## 8. Notas de produção

- **Receiver Cast customizado**: o `CastTransport` envia a URL direta + `customData`
  (timestamp/idiomas) para o receiver informado em `CastConstants.RECEIVER_APP_ID`. O
  `Default Media Receiver` (`CC1AD845`) reproduz a URL, mas ignora o `customData`. Para
  honrar timestamp/idioma de áudio/legenda no caminho Cast, publique um receiver web
  próprio e troque o ID. O caminho **WebSocket local** já honra tudo isso nativamente.
- **Segurança de rede**: `res/xml/network_security_config.xml` libera cleartext para o
  receptor local (`ws://<ip-lan>:8888`) e fluxos HTTP. Em produção, restrinja aos
  domínios reais.
- **Catálogo**: `MediaRepository` usa fluxos públicos de teste. Substitua por Room/Retrofit.
- **HDCP/4K**: o ExoPlayer negocia a maior variante da fonte; em TVs 4K o modo Auto
  seleciona 2160p quando a rede comportar.
