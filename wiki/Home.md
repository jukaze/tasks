# Wiki do Tarefas

Bem-vindo à documentação oficial do **Tarefas**, um aplicativo de gerenciamento de tarefas com tema **Monokai Pro** (claro, escuro e automático), disponível em **Android nativo (Java puro)** e **Web (arquivo único `index.html`)**.

**Versão atual:** `4.0.1`

---

## Navegação rápida

- **[Guia de Uso](Guia-de-Uso)** — Visões, calendário, gestos, menu de contexto, gerenciamento de tags e uso em telas grandes
- **[Sintaxe em Linguagem Natural](Sintaxe-em-Linguagem-Natural)** — Datas, horários, recorrência, prioridades, `#tags`, rascunhos e etapas em linha
- **[Widgets Android](Widgets-Android)** — Widgets nativos **Tarefas · Hoje** e **Tarefas · Agendadas**
- **[Backup e Portabilidade JSON](Backup-e-Portabilidade-JSON)** — Auto Backup do Android, IndexedDB na Web e formato JSON v3
- **[Compilação e Desenvolvimento](Compilacao-e-Desenvolvimento)** — Build sem Gradle com `Makefile`, estrutura do projeto e versionamento
- **[GitHub Actions e Publicação](GitHub-Actions-e-Publicacao)** — Releases automáticas, GitHub Pages e sincronização da Wiki (`sync-wiki`)

---

## Resumo do projeto

| Característica | Detalhe |
| :--- | :--- |
| **Plataformas** | Android (API 26–35) e Web (HTML/CSS/JS puros) |
| **Arquitetura Android** | Java 17 puro (`android.*`), sem Gradle, Kotlin ou WebView |
| **Arquitetura Web** | Arquivo único `index.html` com persistência em IndexedDB |
| **Tema** | Monokai Pro (`Automático`, `Claro` e `Escuro`) |
| **Sincronia** | UI, UX e funcionalidades idênticas entre Android e Web |
| **Portabilidade** | Exportação/importação JSON v3 e Auto Backup nativo no Android |
