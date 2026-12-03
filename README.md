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

## Interface (2.1.0)

Preto, branco e cinza, sem cor. Navegação por controle (D-pad) e por toque.

| Tela | O que faz |
|---|---|
| Home | Destaque com fundo em fade, fileiras de pôsteres (Em alta, Histórico, Recentes, Watch List, Filmes, Séries, Canais) |
| TV | Lista de canais à esquerda, vídeo ao vivo e guia (AGORA / A SEGUIR) à direita |
| Filmes / Séries | Painel de categorias, busca, grade de pôsteres com nota e progresso |
| Detalhe | Sinopse, elenco, duração, Assistir, Watch List e listas de episódios / relacionados |
| Novos & Recentes | Filtros Todos / Filmes / Séries, ordenados pelos mais novos |
| Watch List | Tudo o que foi salvo, com remoção |
| Busca | Campo de pesquisa com filtro por tipo |
| Config | Perfil, reprodução, idioma, conteúdo adulto, arte em P&B, atualização |

## Chave de assinatura

A chave fica em `.toolchain/keys/primeon.jks` (senha em `keystore.pass`) e **não** está no
repositório. Toda versão precisa ser assinada com a mesma chave, senão quem já tem o app
instalado não consegue atualizar.

> A chave da versão 2.0.0 (200) foi perdida e não pode ser recuperada. A 2.1.0 (210) usa
> uma chave nova, por isso quem tem a 2.0.0 instalada precisa **desinstalar** antes de
> instalar a 2.1.0. Guarde `.toolchain/keys/` para as próximas versões.

## GitHub Actions

`.github/workflows/build-apk.yml` compila a cada push em `main` e nas branches `arena/**`.
O build parte do último APK assinado commitado em `release/` (o APK de referência não
precisa ficar no repositório) e publica o APK assinado na release
`v<versionName>-<versionCode>`, com tamanho e SHA-256 nas notas.

Sem os segredos `PRIMEON_KEYSTORE_B64` e `PRIMEON_KEYSTORE_PASS`, o runner gera o APK sem
assinatura (anexado ao run) e publica o APK assinado de `release/`. Com os segredos, o
próprio runner assina e publica o resultado do build.
