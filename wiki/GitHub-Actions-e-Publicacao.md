# GitHub Actions e Publicação

O repositório usa o workflow `.github/workflows/build-and-deploy.yml` para automatizar compilação, releases, hospedagem Web e sincronização da Wiki.

---

## Gatilhos

- Push nas branches `main` ou `master`
- Push de tags no formato `v*` (ex.: `v4.0.0`)
- Execução manual em **Actions → Build APK, Release & GitHub Pages → Run workflow**

---

## Jobs do workflow

### 1. `build-release`

- Lê `VERSION_NAME` e `VERSION_CODE` do `Makefile`.
- Faz cache de `.build/jdk` e `.build/android-sdk`.
- Executa `make release` garantindo o uso de `.build/android-sdk`.
- Usa keystore customizada se os secrets `KEYSTORE_BASE64`, `KEY_ALIAS` e `KEY_PASS` estiverem configurados; caso contrário, gera uma keystore local automaticamente.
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
4. **Assinatura fixa do APK (opcional):** em **Settings → Secrets and variables → Actions**, adicione:
   - `KEYSTORE_BASE64` — keystore em Base64 (`base64 -w0 minha.keystore`)
   - `KEY_ALIAS` — alias da chave
   - `KEY_PASS` — senha da keystore/chave
