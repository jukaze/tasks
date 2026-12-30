# Widgets Android

O aplicativo Android oferece dois widgets nativos para a tela inicial, desenvolvidos em Java puro (`RemoteViews`) com visual integrado ao tema Monokai Pro (claro e escuro).

---

## Widgets disponíveis

### 1. Tarefas · Hoje

- Exibe as tarefas pendentes para hoje (incluindo atrasadas e sem data).
- Mostra o **progresso diário** e a contagem de tarefas.
- Inclui atalho direto para **criação rápida** de uma nova tarefa.
- Permite **concluir tarefas diretamente pelo widget** e abrir a tarefa no app ao tocar nela.

### 2. Tarefas · Agendadas

- Exibe as próximas tarefas com data definida.
- Destaca **datas**, **horários** e **atrasos**.
- Permite **concluir diretamente pelo widget** e abrir os detalhes da tarefa instantaneamente no app.

---

## Como adicionar na tela inicial

1. Toque e segure em um espaço vazio da tela inicial do Android.
2. Abra a opção **Widgets**.
3. Procure por **Tarefas**.
4. Arraste **Tarefas · Hoje** ou **Tarefas · Agendadas** para a tela inicial.
5. Redimensione horizontal ou verticalmente conforme preferir (`minWidth: 250dp`, `minHeight: 110dp`, `targetCellWidth: 4`, `targetCellHeight: 3`).

---

## Atualização e componentes internos

No `AndroidManifest.xml`, os widgets são registrados com:

- `Tarefas$TodayWidgetProvider` — provedor do widget **Tarefas · Hoje**
- `Tarefas$ScheduledWidgetProvider` — provedor do widget **Tarefas · Agendadas**
- `Tarefas$TaskWidgetService` — serviço `RemoteViews` para popular as listas
- `Tarefas$WidgetRouterActivity` — roteador para ações rápidas (concluir, abrir tarefa e criar tarefa)

A atualização periódica está configurada para cada 30 minutos (`updatePeriodMillis="1800000"`), além de atualizações imediatas sempre que tarefas são alteradas ou concluídas no app ou no próprio widget.
