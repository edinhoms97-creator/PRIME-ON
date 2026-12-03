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

## Interface (2.3.0)

Preto, branco e cinza fora das mídias; pôsteres, logos e fundos mantêm as cores reais.
Navegação por controle (D-pad) e por toque.

A barra superior é medida (nada é posicionado à mão): logo, as seis seções (Home, TV,
Filmes, Séries, Novos & Recentes, Watch List), a busca, o sino e o perfil cabem sempre na
mesma linha, e a seção ativa é mostrada só pelo texto (branco e em negrito na Home, pílula
branca nas demais) — sem linha embaixo. O fundo de todas as telas é um degradê quase
preto que termina em preto, com fades pretos nas laterais. Título, grade e barra usam os
mesmos recuos em todas as telas.

| Tela | O que faz |
|---|---|
| Home | Hero em tela cheia (título, tag, ano, classificação, duração, gênero, sinopse, Assistir, Mais informações, indicadores que trocam o item), Em alta, Histórico, Adicionados recentemente, Watch List, Filmes, Séries, Canais |
| TV | Grade de canais com logo, selo AO VIVO, número, nome, programa atual e barra de progresso |
| Filmes | Painel de categorias, busca, grade de 4 colunas com selo IMDb, título sobre a arte e ano / nota no cartão focado |
| Séries | Painel de categorias, grade de 5 colunas com título sobre a arte e sob o cartão |
| Detalhe | Sinopse, informações, Assistir, Watch List e listas de episódios / relacionados (aberto por "Mais informações" na Home) |
| Novos & Recentes | Adicionados recentemente, Filmes, Séries, Vistos recentemente, Continuar assistindo |
| Watch List | Tudo o que foi salvo, filtros por tipo, remoção |
| Busca | Campo de pesquisa com filtro por tipo |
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

## Chave de assinatura

A chave fica em `.toolchain/keys/primeon.jks` (senha em `keystore.pass`) e **não** está no
repositório. Toda versão precisa ser assinada com a mesma chave, senão quem já tem o app
instalado não consegue atualizar.

> A chave da versão 2.0.0 (200) foi perdida e não pode ser recuperada. A 2.1.0 (210), a
> 2.2.0 (220) e a 2.3.0 (230) usam uma chave nova, por isso quem tem a 2.0.0 instalada
> precisa **desinstalar** antes de instalar uma delas. A 2.3.0 atualiza a 2.1.0 e a 2.2.0
> normalmente. Guarde `.toolchain/keys/` para as próximas versões.

## GitHub Actions

`.github/workflows/build-apk.yml` compila a cada push em `main` e nas branches `arena/**`.
O build parte do último APK assinado commitado em `release/` (o APK de referência não
precisa ficar no repositório) e publica o APK assinado na release
`v<versionName>-<versionCode>`, com tamanho e SHA-256 nas notas.

Sem os segredos `PRIMEON_KEYSTORE_B64` e `PRIMEON_KEYSTORE_PASS`, o runner gera o APK sem
assinatura (anexado ao run) e publica o APK assinado de `release/`. Com os segredos, o
próprio runner assina e publica o resultado do build.
