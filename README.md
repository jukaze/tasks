# Tarefas

Aplicativo de gerenciamento de tarefas com **9 temas** (incluindo **Monokai Pro** como padrão), agendamento em linguagem natural e sincronia visual e funcional entre **Android nativo (Java puro)** e **Web (arquivo único `index.html`)**.

**Versão atual:** `4.3.0` · **Android:** API 26–35 (Java 17 puro, sem Gradle/Kotlin/WebView) · **Web:** HTML, CSS e JavaScript puros com IndexedDB

---

## Recursos

- **Linguagem natural na criação de tarefas**
  - Reconhecimento automático de datas, horários, recorrência, exceções (`menos nos feriados`, `exceto sexta`), feriados nacionais e datas festivas (`no reveillon`, `no natal`, `festa junina`, `7 de setembro`), prioridades (`:1`, `:2`, `:3`) e `#tags`
  - Expressões temporais permanecem no título e se atualizam automaticamente com o tempo (`daqui 5 dias` → `amanhã` → `hoje`, `daqui 3 horas` → `agora`)
  - Detecção de conflitos de horário e suporte a rascunhos
- **Visões organizadas**
  - **Hoje**, **Agendadas**, **Calendário**, **Rascunhos**, **Recorrentes**, **Concluídas** e **Lixeira** (retenção de 30 dias)
  - Menu hambúrguer em telas menores e barra lateral fixa em tablets/desktops (`>= 720px/dp`)
- **Calendário aprimorado**
  - Células ampliadas (`58px/dp`) com indicadores individuais por prioridade (alta, média e baixa) para até 4 tarefas
  - Badges agrupados com contagem numérica por prioridade quando o limite visual é excedido
  - Destaque em roxo para todos os feriados e datas comemorativas reconhecidos pelo app, lista do mês e banner informativo no dia selecionado
- **Widgets nativos para Android**
  - **Tarefas · Hoje** com progresso diário, contagem e atalho para criação rápida
  - **Tarefas · Agendadas** com próximas tarefas, datas e atrasos
  - Conclusão direta pelo widget e abertura instantânea da tarefa no app
- **Interface 100% feita do zero**
  - 9 temas em Configurações (**Monokai Pro**, **Nord Theme**, **Tokyo Night**, **Modus**, **Everforest**, **Gruvbox**, **Srcery**, **Gotham** e **Sakura**), desativando automaticamente **Automático**, **Claro** ou **Escuro** conforme a disponibilidade do tema
  - Modais, dropdowns, seletores, toasts, animações rápidas e página dedicada para **Gerenciar tags**
  - Cartões com deslize horizontal, etapas expansíveis, menu por botão direito / toque longo e busca global
- **Backup e portabilidade**
  - Backup na nuvem nativo do Android via `BackupAgent` + Auto Backup (`backup_rules.xml` e `data_extraction_rules.xml`)
  - Notificações no horário agendado e resumo de tarefas atrasadas a cada 10 minutos (Android e Web)
  - Exportação e importação **JSON (v3)** via Storage Access Framework (Android) e arquivo/área de transferência (Web e Android), disponíveis em Configurações
- **Changelog integrado**
  - Histórico acessível dentro do app com formatação Markdown preservada a partir do [`CHANGELOG.md`](CHANGELOG.md)

---

## Estrutura do projeto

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

## Como compilar o app Android (Debian 12+)

Nenhuma instalação global de Gradle, Kotlin ou Android Studio é necessária. O `Makefile` baixa automaticamente o **Eclipse Temurin JDK 17 portátil**, o **Android SDK 35 mínimo** e o `adb` dentro de `.build/`, compilando diretamente com `aapt2`, `javac`, `d8`, `zipalign` e `apksigner`.

```bash
# Dependências base (se ainda não estiverem instaladas)
make install-deps

# Compilar APK Debug (padrão)
make

# Compilar APK Release
make release

# Instalar APK Debug via adb em dispositivo conectado
make install

# Acompanhar logs do app
make log

# Limpar saídas de compilação (.build/out e .build/tmp)
make clean

# Remover completamente o diretório .build/
make distclean
```

Os APKs gerados ficam em:

- Debug: `.build/out/app-debug.apk`
- Release: `.build/out/app-release.apk`

Para assinar com uma keystore própria:

```bash
make release KEYSTORE=/caminho/minha.keystore KEY_ALIAS=meu_alias KEY_PASS=minha_senha
```

---

## Versão Web

A versão web está inteiramente contida em [`index.html`](index.html), sem dependências externas ou etapa de build.

- Abra o arquivo `index.html` diretamente no navegador, ou sirva a pasta localmente (ex.: `python3 -m http.server 3000`).
- Os dados são salvos localmente no **IndexedDB** do navegador.

---

## Documentação (Wiki)

A documentação completa está em [`wiki/`](wiki/Home.md):

- [Início](wiki/Home.md)
- [Guia de Uso](wiki/Guia-de-Uso.md)
- [Sintaxe em Linguagem Natural](wiki/Sintaxe-em-Linguagem-Natural.md)
- [Widgets Android](wiki/Widgets-Android.md)
- [Backup e Portabilidade JSON](wiki/Backup-e-Portabilidade-JSON.md)
- [Compilação e Desenvolvimento](wiki/Compilacao-e-Desenvolvimento.md)
- [GitHub Actions e Publicação](wiki/GitHub-Actions-e-Publicacao.md)

---

## GitHub Actions (Releases, GitHub Pages e Wiki)

O workflow [`.github/workflows/build-and-deploy.yml`](.github/workflows/build-and-deploy.yml) é executado automaticamente em:

- Push para `main` ou `master`
- Push de tags no formato `v*` (ex.: `v4.3.0`)
- Execução manual (**Actions → Build APK, Release & GitHub Pages → Run workflow**)

O que ele faz:

1. **Compilar APK e publicar Release (`build-release`)**
   - Lê `VERSION_NAME` e `VERSION_CODE` do `Makefile`
   - Faz cache de `.build/jdk` e `.build/android-sdk`
   - Executa `make release`
   - Extrai as notas da versão correspondente do `CHANGELOG.md`
   - Publica o APK (`tarefas-vX.Y.Z.apk`) e o arquivo `SHA256SUMS.txt` nas **Releases** do repositório e nos artefatos da execução
2. **Publicar versão Web no GitHub Pages (`deploy-pages`)**
   - Publica `index.html` e `CHANGELOG.md` (com `.nojekyll`) automaticamente no GitHub Pages
3. **Sincronizar Wiki (`sync-wiki`)**
   - A cada push em `main` (ou execução manual), publica todos os arquivos `wiki/*.md` na aba **Wiki** do repositório

### Configuração no repositório

1. **GitHub Pages:** acesse **Settings → Pages → Build and deployment → Source** e selecione **GitHub Actions**.
2. **Wiki:** ative **Settings → Features → Wikis** e crie a primeira página manualmente uma única vez para inicializar o repositório `.wiki.git`.
3. **Permissões do workflow:** em **Settings → Actions → General → Workflow permissions**, garanta que **Read and write permissions** esteja habilitado (o workflow também declara `contents: write`, `pages: write` e `id-token: write`).
4. **Assinatura customizada (opcional):** caso queira assinar o APK de release com uma chave fixa (recomendado para permitir atualizações contínuas sem desinstalar), adicione em **Settings → Secrets and variables → Actions**:
   - `KEYSTORE_BASE64`: conteúdo da sua keystore codificado em Base64 (`base64 -w0 minha.keystore`)
   - `KEY_ALIAS`: alias da chave
   - `KEY_PASS`: senha da keystore/chave

   Se esses secrets não forem definidos, o workflow gera e utiliza uma keystore local automaticamente via `make keystore`.

---

## Histórico de versões

Consulte o [`CHANGELOG.md`](CHANGELOG.md) para ver todas as mudanças, correções e versões publicadas.
