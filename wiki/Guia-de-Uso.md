# Guia de Uso

O **Tarefas** foi projetado com foco mobile-first e adaptação automática para tablets e laptops, mantendo exatamente a mesma experiência no app Android e na versão Web.

---

## Visões disponíveis

- **Hoje** — Tarefas pendentes sem data ou com prazo até hoje, incluindo tarefas atrasadas.
- **Agendadas** — Tarefas pendentes que possuem data definida.
- **Calendário** — Visão mensal com navegação entre meses e painel de tarefas do dia selecionado.
- **Rascunhos** — Tarefas criadas com `!` que ainda não entraram na lista ativa.
- **Recorrentes** — Tarefas com regra de repetição configurada (diária, semanal, mensal, anual ou personalizada).
- **Concluídas** — Histórico de tarefas concluídas.
- **Lixeira** — Tarefas excluídas, mantidas por **30 dias** antes da remoção automática.
- **Configurações** — Último item do menu lateral, reunindo tema, notificações, gerenciamento de tags, portabilidade JSON, guia rápido, changelog e limpeza de dados.

---

## Navegação responsiva

- **Telas menores (`< 720px/dp`):** menu hambúrguer recolhível.
- **Telas maiores (`>= 720px/dp`):** a barra lateral permanece sempre visível à esquerda, independentemente da página aberta. As telas de busca e detalhes são renderizadas dentro do painel principal, e trocar de visão salva e fecha sobreposições automaticamente.
- Conteúdo, compositor, busca e detalhes utilizam largura confortável centralizada (`680px/dp`).

---

## Calendário

As células dos dias foram ampliadas (`58px/dp`) para exibir mais informações com clareza:

- **Até 4 tarefas no dia:** cada tarefa é representada por um indicador colorido de acordo com sua prioridade (**alta**, **média** ou **baixa**).
- **Mais de 4 tarefas no dia:** os indicadores são agrupados por tipo de prioridade, exibindo a cor correspondente junto com o número de tarefas daquela prioridade.
- **Feriados e datas comemorativas:** todos os feriados nacionais do Brasil e datas comemorativas reconhecidos pelo app são destacados em **roxo** no calendário e no seletor de datas, com lista clicável do mês e banner informativo no painel do dia selecionado.
- **Exceções em recorrências:** pelo modal de agendamento (ou linguagem natural), é possível ativar **Pular feriados nacionais**, ignorar dias da semana ou excluir datas específicas.
- As cores se adaptam automaticamente entre os temas claro e escuro, incluindo alto contraste para o dia selecionado.

---

## Interações e gestos

- **Deslizar para a direita:** conclui a tarefa (ou reabre quando já concluída).
- **Deslizar para a esquerda:** move a tarefa para a Lixeira (30 dias).
- **Clique com botão direito ou tocar e segurar:** abre o menu de opções da tarefa.
- **Etapas (subtarefas):** podem ser expandidas diretamente no cartão. Ao concluir uma tarefa com etapas pendentes, o app solicita confirmação (cancelar ou concluir tudo junto).
- **Tela de detalhes:** edição completa de título, notas, data/hora, recorrência, prioridade, tags e etapas.

---

## Busca global e tags

- A **busca global** filtra por texto, tags, prioridade e status.
- Em **Configurações → Gerenciar tags**, é possível:
  - Criar novas tags
  - Renomear tags existentes (com validação)
  - Excluir tags
  - Visualizar a quantidade de tarefas associadas a cada tag

---

## Aparência e Changelog

- Em **Configurações → Aparência**, escolha o tema (**Monokai Pro**, **Nord Theme**, **Tokyo Night**, **Modus**, **Everforest**, **Gruvbox**, **Srcery**, **Gotham** ou **Sakura**) e o modo:
  - **Automático** (segue o sistema — disponível em temas claro + escuro)
  - **Claro** (desativado em temas apenas escuros: Nord Theme, Srcery e Gotham)
  - **Escuro** (desativado no tema apenas claro: Sakura)
- Em **Configurações → Notificações**, ative **Lembretes ativos** para receber alertas no horário agendado e resumos de tarefas atrasadas a cada **10 minutos**.
- Em **Configurações → Ver changelog**, todo o histórico do `CHANGELOG.md` é exibido dentro do app com formatação Markdown preservada.
