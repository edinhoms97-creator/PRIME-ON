# PRIME-ON

PRIME ON é um player Xtream para Android TV (TV ao vivo, filmes, séries, busca e perfis).
O APK é montado a partir de `src/` mais as bibliotecas e os recursos do APK de referência.

## Build local

    python3 tools/setup_toolchain.py   # baixa Java, apktool, D8, apksigner e android-28.jar
    ./tools/build.sh                   # gera dist/PRIME-ON-<versionName>-<versionCode>.apk

Variáveis:

| Variável | Efeito |
|---|---|
| `BASE_APK` | APK de partida (padrão `work/xapk/base.apk`) |
| `SKIP_SIGN=1` | Para antes de assinar e deixa `build/primeon-unsigned.apk` |
| `PRIMEON_KEYSTORE_B64` / `PRIMEON_KEYSTORE_PASS` | Chave de assinatura (base64 do `.jks` e senha) |

`python3 tools/check_apk.py <apk>` confere que o resultado é um APK único e instalável
(não um XAPK/APKS).

Para gerar uma nova versão: altere `VERSION_CODE` / `VERSION_NAME` em
`src/com/primeon/app/App.java`, rode
`BASE_APK=release/PRIME-ON-<versão anterior>.apk ./tools/build.sh`, copie o APK de `dist/`
para `release/` e faça o commit. O APK de partida é sempre o último de `release/`.

## Interface (2.4.0)

Layout em paisagem 16:9, em código nativo (sem WebView), medido a partir da página de
referência: 1 unidade (u) = 1/640 da largura da tela. Preto, branco e cinza fora das
mídias; pôsteres, logos e fundos mantêm as cores reais. Navegação por controle (D-pad) e
por toque.

- **Barra superior** (38 u): logo, as seis seções (Home, TV, Filmes, Séries, Novos &
  Recentes, Watch List), a busca, o sino e o perfil; a seção ativa fica branca, com uma
  linha branca embaixo na Home.
- **Home**: hero de 259 u com título em Cinzel, tag, metadados, sinopse, Assistir, Mais
  informações e Watch List; fileiras de 6 cartões (Em alta, Histórico, Séries em destaque,
  Lançamentos, Canais ao vivo, Minha lista).
- **Catálogos**: coluna de categorias de 140,8 u com busca, grades de 4 colunas (Filmes),
  5 colunas (Séries) e 5 colunas de canais (TV); cartões com raio de 8 u em cinco estilos
  (canal, título sobre a arte, título sob o cartão, Home, miniatura 16:10).
- **Detalhes**: modal com hero em escala de cinza, botão de fechar, sinopse, Assistir,
  Minha lista, temporadas / episódios e títulos parecidos.
- **Novos & Recentes, Watch List, Busca**: páginas de largura total com abas (chips) e
  grade de miniaturas 16:10 ou o estilo de cada seção.
- **Player**: 16:9, botão central de pausa, barra inferior com botões de 22 u, painel de
  opções de 175 u e avisos em pílula branca.
- **Fontes**: Inter, Cinzel, Oswald e Montserrat embutidas (`assets/fonts/`, instaladas
  no APK por `tools/prepare.py`; `tools/fonts.py` converte os `.woff2` em `.ttf`).

| Tela | O que faz |
|---|---|
| Home | Hero 16:9 (título, tag, metadados, sinopse, Assistir, Mais informações, Watch List, indicadores que trocam o item), Em alta, Histórico, Séries em destaque, Lançamentos, Canais ao vivo, Minha lista |
| TV | Coluna de categorias, grade de canais com logo, selo AO VIVO, número, nome, programa atual e barra de progresso |
| Filmes | Coluna de categorias, busca, grade de 4 colunas com selo IMDb, título sobre a arte e ano / nota no cartão focado |
| Séries | Coluna de categorias, busca, grade de 5 colunas com título sobre a arte e sob o cartão |
| Detalhe | Modal com hero em escala de cinza, sinopse, informações, Assistir, Minha lista, episódios e títulos parecidos (aberto por "Mais informações" na Home) |
| Novos & Recentes | Abas: Todos, Filmes, Séries, Visto, Continuar |
| Watch List | Tudo o que foi salvo, abas por tipo com contagem, ordenação e remoção |
| Busca | Campo de pesquisa com abas por tipo e contagem |
| Config | Perfil, reprodução, categorias, dados, atualizações, sobre |

Clicar ou dar OK em qualquer item (Home, grades, busca, Watch List, Novos & Recentes,
detalhes) abre direto o reprodutor nativo, em paisagem 16:9. O toque longo continua
alternando a Watch List.

O reprodutor é nativo (Media3 / ExoPlayer): 16:9, toque e D-pad, troca de canal, áudio,
legendas, qualidade, proporção, reconexão automática e painel de erro amigável. Nenhum
erro de rede, fluxo ou decodificador fecha o aplicativo.

Cada item tem vários endereços (o contêiner informado pelo painel e as saídas habituais do
Xtream: `.ts`, `.m3u8`, `.mp4`, `.mkv`); o reprodutor passa sozinho para o próximo quando
um formato falha ou o servidor demora. As listas `.m3u8` são lidas por `HlsStream`
(`src/com/primeon/app/net/HlsStream.java`), que transforma a playlist em um fluxo contínuo
para o pipeline progressivo — o Media3 do APK de referência não tem o módulo HLS. O teste
`./tools/hlstest/run.sh` cobre esse código (playlist mestre, janela ao vivo, AES-128,
byte range, init fMP4, seek, redirecionamento).

## Interface HTML (2.6.1)

`web/prime-on.html` é a página do PRIME ON em **arquivo único** (HTML + CSS + JS, 488 KB),
em paisagem 16:9. No aplicativo ela abre em tela cheia (`WebActivity`, WebView dentro da
mesma caixa 16:9 das telas nativas) pelo ícone de globo da barra superior ou por
Config > Sobre > **Interface HTML 16:9**. A Home nativa (`HomePage.java` /
`HomeActivity.java`) continua intacta.

- **Dados reais**: quando a página termina de carregar, `WebActivity` monta o catálogo do
  perfil ativo (`Repository`: categorias, canais, filmes, séries, Watch List, histórico e
  progresso) e entrega em `window.PrimeOn.setData(...)`; a lista de exemplo da página não
  é mais usada. O que a lista não traz (sinopse, backdrop, duração, classificação,
  gêneros) chega depois, por item, e os episódios de cada série e o guia dos canais são
  carregados sob demanda (`setEpisodes`, `setEpg`).
- **Player nativo**: `useNativePlayer: true`; o botão Assistir chama
  `PrimeOnBridge.play(json)` e abre o `PlayerActivity` (ExoPlayer), com os canais da mesma
  categoria ou a série inteira como playlist.
- **Ponte** (`window.PrimeOnBridge`, `@JavascriptInterface`): `play`, `onOpenDetail`,
  `onSeasonSelected`, `onHistoryAdded`, `onWatchListChanged`, `onProgressSaved`,
  `onReady`, e `onHistoryCleared` / `onWatchListCleared` (os itens "Limpar histórico" e
  "Esvaziar Watch List" da página, que não mandam evento). A Watch List e o histórico
  mostrados são os do aplicativo.
- **Nada inventado**: a página preenche o que falta com padrões (ano atual, "14+",
  "90 min", "0.0", uma temporada, um programa de TV de exemplo). Um script injetado pela
  `WebActivity` esconde essas partes enquanto o painel não informa o valor, tira do menu
  "Restaurar dados de exemplo" e ajusta o nome que aparece no lugar do logo dos canais sem
  imagem: uma linha só, do tamanho da caixa do logo, sem passar por cima dos selos do
  cartão. O arquivo da página não é alterado.
- **Limite**: a página desenha a lista inteira de uma vez; por isso a tela HTML mostra os
  primeiros 400 filmes, 300 séries e 500 canais (o que está na Watch List e no histórico
  vem primeiro). As telas nativas continuam com o catálogo inteiro.
- **Controle**: setas, OK / Enter, Tab e Voltar (= Esc) vão direto para a página; as teclas
  de mídia do controle viram os atalhos do player (Espaço, N, P, J, L).

`tools/prepare.py` copia `web/prime-on.html` para `assets/web/` do APK e
`tools/check_apk.py` confere que ele está lá.

## Chave de assinatura

A chave fica em `.toolchain/keys/primeon.jks` (senha em `keystore.pass`) e **não** está no
repositório. Toda versão precisa ser assinada com a mesma chave, senão quem já tem o app
instalado não consegue atualizar.

> A chave da versão 2.0.0 (200) foi perdida e não pode ser recuperada. A 2.1.0 (210), a
> 2.2.0 (220) e a 2.3.0 (230) usavam uma segunda chave, que também foi perdida quando o
> ambiente de build foi recriado (ela existia só em `.toolchain/keys/`). A 2.4.0 (240)
> está assinada com uma terceira chave, por isso quem tem a 2.0.0–2.3.0 instalada precisa
> **desinstalar** antes de instalar a 2.4.0. A 2.5.0 (250), a 2.6.0 (260) e a 2.6.1 (261)
> usam a mesma chave da 2.4.0, então quem tem a 2.4.0, a 2.5.0 ou a 2.6.0 atualiza
> normalmente. Essa chave está guardada em `/PRIME ON/keys/`
> no Dropbox (`primeon.jks` e `keystore.pass`): copie os dois arquivos para
> `.toolchain/keys/` antes de um build local, ou cadastre-os como os segredos
> `PRIMEON_KEYSTORE_B64` e `PRIMEON_KEYSTORE_PASS` do repositório.

## GitHub Actions

`.github/workflows/build-apk.yml` compila a cada push em `main` e nas branches `arena/**`.
O build parte do último APK assinado commitado em `release/` (o APK de referência não
precisa ficar no repositório) e publica o APK assinado na release
`v<versionName>-<versionCode>`, com tamanho e SHA-256 nas notas.

Sem os segredos `PRIMEON_KEYSTORE_B64` e `PRIMEON_KEYSTORE_PASS`, o runner gera o APK sem
assinatura (anexado ao run) e publica o APK assinado de `release/`. Com os segredos, o
próprio runner assina e publica o resultado do build.
