# GitHub Actions e Publicação

O repositório usa o workflow `.github/workflows/build-and-deploy.yml` para automatizar compilação, releases, hospedagem Web e sincronização da Wiki.

---

## Gatilhos

- Push nas branches `main` ou `master`
- Push de tags no formato `v*` (ex.: `v4.0.2`)
- Execução manual em **Actions → Build APK, Release & GitHub Pages → Run workflow**

---

## Jobs do workflow

### 1. `build-release`

- Lê `VERSION_NAME` e `VERSION_CODE` do `Makefile`.
- Faz cache de `.build/jdk` e `.build/android-sdk`.
- Decodifica a keystore em Base64 configurada nos secrets do repositório (`KEYSTORE_BASE64`, `KEYSTORE_PASS`, `KEY_ALIAS` e `KEY_PASS`).
- Executa `make release` garantindo o uso de `.build/android-sdk`.
- Extrai as notas da versão correspondente do `CHANGELOG.md`.
- Publica `tarefas-vX.Y.Z.apk` e `SHA256SUMS.txt` nos artefatos da execução e na aba **Releases**.

### 2. `deploy-pages`

- Executado em pushes para `main`/`master` ou disparo manual.
- Prepara `_site/` com `index.html`, `CHANGELOG.md` e `.nojekyll`.
- Publica automaticamente no **GitHub Pages**.

### 3. `sync-wiki`

- Executado a cada push em `main` ou disparo manual.
- Clona o repositório `.wiki.git` do próprio projeto usando `GITHUB_TOKEN`.
- Sincroniza todos os arquivos `wiki/*.md` (incluindo `Home.md` e `_Sidebar.md`), removendo páginas antigas que não existem mais em `wiki/`.
- Faz commit e push somente quando houver alterações reais.

---

## Configuração inicial no GitHub

1. **GitHub Pages:** acesse **Settings → Pages → Build and deployment → Source** e selecione **GitHub Actions**.
2. **Wiki:** ative a aba **Wiki** em **Settings → Features → Wikis** e crie a primeira página manualmente uma única vez para que o repositório `.wiki.git` seja inicializado pelo GitHub.
3. **Permissões:** em **Settings → Actions → General → Workflow permissions**, selecione **Read and write permissions**.
4. **Assinatura do APK (obrigatória no workflow):** em **Settings → Secrets and variables → Actions**, adicione:
   - `KEYSTORE_BASE64` — keystore `.jks` ou `.keystore` codificada em Base64 (`base64 -w0 minha.keystore`)
   - `KEYSTORE_PASS` — senha da keystore
   - `KEY_ALIAS` — alias da chave privada
   - `KEY_PASS` — senha da chave privada (se for igual à senha da keystore, use o mesmo valor)
