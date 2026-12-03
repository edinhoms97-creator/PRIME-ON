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

## Chave de assinatura

A chave fica em `.toolchain/keys/primeon.jks` (senha em `keystore.pass`) e **não** está no
repositório. Toda versão precisa ser assinada com a mesma chave, senão quem já tem o app
instalado não consegue atualizar.

## GitHub Actions

`.github/workflows/build-apk.yml` compila a cada push em `main` e nas branches `arena/**`.
O build parte do último APK assinado commitado em `release/` (o APK de referência não
precisa ficar no repositório) e publica o APK assinado na release
`v<versionName>-<versionCode>`, com tamanho e SHA-256 nas notas.

Sem os segredos `PRIMEON_KEYSTORE_B64` e `PRIMEON_KEYSTORE_PASS`, o runner gera o APK sem
assinatura (anexado ao run) e publica o APK assinado de `release/`. Com os segredos, o
próprio runner assina e publica o resultado do build.
