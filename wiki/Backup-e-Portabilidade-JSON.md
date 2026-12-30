# Backup e Portabilidade JSON

Seus dados pertencem a você e ficam armazenados localmente tanto no Android quanto na versão Web, com suporte a backup na nuvem nativo do Android e exportação/importação **JSON (v3)**.

---

## Onde os dados são salvos

### Android

- `tarefas_prefs.xml` (`SharedPreferences`) — preferências do app (tema, notificações e estado do guia inicial).
- `tarefas_data.json` (arquivo interno) — tarefas, tags e metadados de recorrência.
- **Backup na nuvem nativo:** implementado via `Tarefas$TarefasBackupAgent` + Auto Backup (`backup_rules.xml` e `data_extraction_rules.xml` para Android 12+), notificando automaticamente o `BackupManager` ao salvar alterações.

### Web

- **IndexedDB** do navegador:
  - `tarefas_data` — tarefas, tags e `overdueRecurring`.
  - `tarefas_prefs` — `themeMode`, `notificationsEnabled`, `welcomeSeen`, `lastOverdueNotifyHour` e `notifiedDueKeys`.

---

## Exportação e importação JSON (v3)

Os botões de portabilidade ficam exclusivamente na página **Configurações → Exportar / Importar JSON**.

- **Exportar arquivo `.json`:**
  - No Android, usa o **Storage Access Framework** (não exige permissão de armazenamento).
  - Na Web, baixa o arquivo `.json` diretamente pelo navegador.
- **Copiar para a área de transferência:** copia o JSON completo para colar onde desejar.
- **Importar dados:** permite escolher entre:
  - **Mesclar** com os dados existentes
  - **Substituir** completamente os dados atuais

---

## Estrutura do payload v3

```json
{
  "version": 3,
  "tags": [],
  "tasks": [],
  "overdueRecurring": []
}
```

| Campo | Descrição |
| :--- | :--- |
| `version` | Versão do esquema (`3`) |
| `tags` | Lista de tags criadas pelo usuário |
| `tasks` | Lista completa de tarefas (ativas, rascunhos, arquivadas e na lixeira) |
| `overdueRecurring` | Registros auxiliares de ocorrências recorrentes atrasadas |
