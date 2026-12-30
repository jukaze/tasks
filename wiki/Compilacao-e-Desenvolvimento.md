# Compilação e Desenvolvimento

O projeto adota uma estrutura plana e mínima, sem Gradle, Kotlin, WebView ou bibliotecas externas.

---

## Estrutura de arquivos

```text
.
├── .github/
│   └── workflows/
│       └── build-and-deploy.yml
├── wiki/
│   ├── Home.md
│   ├── _Sidebar.md
│   └── *.md
├── AndroidManifest.xml
├── CHANGELOG.md
├── Makefile
├── README.md
├── Tarefas.java
└── index.html
```

---

## Requisitos (Debian 12+)

Utilitários base instalados via `apt`:

```bash
make install-deps
# Equivalente a: sudo apt-get install -y curl unzip zip ca-certificates
```

O restante da toolchain é baixado automaticamente dentro de `.build/` na raiz do projeto:

- **Eclipse Temurin JDK 17 portátil** (`.build/jdk`)
- **Android SDK 35 mínimo + `build-tools;35.0.0` + `adb`** (`.build/android-sdk`)
- Pipeline direto: `aapt2` → `javac` → `d8` → `zipalign` → `apksigner`

---

## Comandos do Makefile

| Comando | Ação |
| :--- | :--- |
| `make` ou `make debug` | Compila `.build/out/app-debug.apk` |
| `make release` | Compila `.build/out/app-release.apk` |
| `make setup` | Baixa JDK 17, Android SDK 35 e gera a keystore local |
| `make install` | Compila e instala o APK Debug via `adb` |
| `make log` | Exibe o `logcat` filtrado para `app.tarefas` |
| `make clean` | Remove `.build/out` e `.build/tmp` |
| `make distclean` | Remove todo o diretório `.build/` |

---

## Assinatura customizada

Por padrão, o `Makefile` gera `.build/debug.keystore` com alias `androiddebugkey` e senha `android`. Caso variáveis como `KEYSTORE`, `KEY_ALIAS` ou `KEY_PASS` sejam exportadas vazias no ambiente, os valores padrão são restaurados automaticamente.

Para assinar com uma keystore própria:

```bash
make release KEYSTORE=/caminho/minha.keystore KEY_ALIAS=meu_alias KEY_PASS=minha_senha
```

---

## Versionamento e Changelog

As versões seguem o formato `MAJOR.REGULAR.MINOR` (`VERSION_NAME` e `VERSION_CODE` no `Makefile`):

- **Minor** (`x.y.Z`): correções de bugs e pequenos ajustes
- **Regular** (`x.Y.0`): alterações mais significativas
- **Major** (`X.0.0`): novas funções ou mudanças muito significativas

Cada versão é registrada no `CHANGELOG.md` no formato:

```markdown
## VERSÃO - ANO-MES-DIA - HORA: N mudanças
- Descrição breve
  - Sub-item relacionado
```

> Lembre-se de manter `Tarefas.java`, `index.html`, `Makefile` e `CHANGELOG.md` sempre sincronizados.
