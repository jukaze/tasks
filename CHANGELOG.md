# Changelog

## 4.3.0 - 2027-01-02 - 05:54: 3 mudanças
- Adicionado seletor de tema em **Configurações → Aparência** com 9 paletas completas (Android e Web)
  - Temas com claro e escuro: **Monokai Pro** (padrão), **Tokyo Night**, **Modus**, **Everforest** e **Gruvbox**
  - Temas apenas escuros: **Nord Theme**, **Srcery** e **Gotham**
  - Tema apenas claro: **Sakura**
- Botões de modo (**Automático**, **Claro** e **Escuro**) agora são desativados automaticamente conforme a disponibilidade do tema selecionado
- Atualização sincronizada da versão para `4.3.0`

## 4.2.0 - 2027-01-02 - 05:48: 3 mudanças
- Expressões de agendamento agora permanecem no título da tarefa e são atualizadas automaticamente com o passar do tempo em Android e Web
  - Exemplos por dias: `daqui 5 dias` → `daqui 3 dias` → `amanhã` → `hoje` → `ontem` → `há X dias`
  - Exemplos por horas/minutos: `daqui 3 horas` → `daqui 1 hora` → `daqui 30 minutos` → `agora` → `há X min`
  - Atualização ao vivo a cada 30 segundos em títulos visíveis, além de widgets, notificações e alertas de conflito
- Ampliação das variantes de frases em linguagem natural (Android e Web)
  - Novos offsets e números por extenso (`daqui 5 dias`, `em 20 dias`, `dentro de 2 horas`, `daqui meia hora`, `daqui uma hora e meia`, `daqui a pouco`, `logo mais`, `mais tarde`, `quinzena`, `bimestre`, `trimestre`, `semestre`)
  - Novos atalhos de data/hora (`esta noite`, `hoje cedo`, `amanhã cedo`, `próxima semana`, `meio da semana/mês/ano`, `último/primeiro dia do mês/ano`, `DD-MM-YYYY`, `YYYY-MM-DD`, `às 10 e meia`, `meio-dia e meia`, `no almoço`, `fim da tarde`)
  - Novas recorrências e exceções (`dia sim dia não`, `semana sim semana não`, `de N em N dias`, `de segunda a sábado`, `todo fds`, `dia X de todo mês`, `com exceção de`, `a não ser`, `festa junina`, `7 de setembro`)
- Atualização sincronizada da versão para `4.2.0`

## 4.1.0 - 2027-01-02 - 04:59: 4 mudanças
- Tarefas recorrentes atrasadas agora coexistem com a ocorrência prevista de hoje em Hoje, Agendadas, Widgets e Calendário
  - Correção no avanço de recorrência Web (`nextOccurrenceDate`) para não pular o dia de hoje ao concluir uma tarefa atrasada
  - Correção na exibição Web para não marcar ocorrências previstas como atrasadas
  - Correção no calendário Android para projetar ocorrências de tarefas atrasadas há mais de 120 dias
- Aba **Arquivadas** e botões/ações de arquivar renomeados para **Concluídas** / **Concluir** (seção renomeada para **HISTÓRICO**)
  - Correção no gesto de deslizar para a direita no Android em tarefas concluídas para reabrir corretamente
- Destaque em roxo estendido a todos os 18 feriados e datas comemorativas reconhecidos pelo app (`Quarta-feira de Cinzas`, `São João`, `Véspera de Natal` e `Réveillon` adicionados ao calendário e seletor de datas)
  - Correção em `isHoliday` na Web para alinhar com o Android e pular apenas feriados nacionais em recorrências (5 bugs corrigidos)
- Atualização sincronizada da versão para `4.1.0`

## 4.0.2 - 2026-12-30 - 12:32: 3 mudanças
- Workflow atualizado para exigir e assinar o APK Release com a keystore em Base64 dos secrets do repositório
- Suporte no `Makefile` para `STORE_PASS` e passagem segura de senha ao `apksigner` via variáveis de ambiente
- Atualização sincronizada da versão para `4.0.2`

## 4.0.1 - 2026-12-30 - 10:47: 3 mudanças
- Notificações de tarefas atrasadas passaram a ser enviadas a cada 10 minutos em Android e Web
- Correção no reagendamento de alarmes no Android para preservar o intervalo após edições e cobrir tarefas que vencem com o app fechado (1 bug corrigido)
- Atualização sincronizada da versão para `4.0.1`

## 4.0.0 - 2026-12-30 - 05:25: 3 mudanças
- Suporte a feriados nacionais do Brasil e exceções em agendamentos e linguagem natural
  - Reconhecimento de datas festivas (ex.: `no reveillon`, `no natal`, `na páscoa`, `no carnaval`, `em tiradentes`)
  - Exceções em recorrências via texto (`menos nos feriados`, `exceto natal`, `exceto sexta`, `menos dia 25/12`) e pelo modal de agendamento
  - Correção do suporte a dias abreviados (`seg`, `qua`, `sex`) no parser Android
- Destaque visual em roxo para feriados no calendário, lista de feriados do mês e banner no painel do dia
- Atualização sincronizada da versão para `4.0.0`

## 3.1.0 - 2026-12-29 - 08:11: 2 mudanças
- Aumento do tamanho dos dias no calendário para exibir mais indicadores de tarefas
  - Células ampliadas para 58px/dp com espaçamento balanceado
  - Indicadores individuais por prioridade (alta, média e baixa) para até 4 tarefas
  - Indicadores agrupados com contagem numérica por tipo de prioridade quando houver mais tarefas do que o limite visual
- Atualização sincronizada da versão para `3.1.0`

## 3.0.0 - 2026-12-29 - 07:56: 2 mudanças
- Widgets nativos para a tela inicial do Android
  - Widget **Tarefas · Hoje** com progresso diário, contagem e criação rápida
  - Widget **Tarefas · Agendadas** com próximas tarefas, datas e atrasos
  - Conclusão direta pelo widget e abertura instantânea da tarefa no app
- Atualização sincronizada da versão para `3.0.0`

## 2.1.1 - 2026-12-28 - 09:03: 2 mudanças
- Atualização do formato dos títulos no `CHANGELOG.md` para `VERSÃO - ANO-MES-DIA - HORA: N mudanças`
- Atualização sincronizada da versão para `2.1.1`

## 2.1.0 - 2026-12-28 - 08:51: 3 mudanças
- Criação do `CHANGELOG.md` com o histórico completo do app
- Acesso ao changelog dentro do app com formatação Markdown preservada
  - Nova página **Changelog** acessível em Configurações
  - Suporte a títulos, listas, sub-itens, negrito e código em Web e Android
- Atualização sincronizada da versão para `2.1.0`

## 2.0.0 - 2026-12-28 - 08:06: 2 mudanças
- Nova página **Gerenciar tags** acessível por Configurações
  - Criação, renomeação com validação e exclusão de tags
  - Exibição da contagem de tarefas associadas por tag
- Atualização sincronizada da versão para `2.0.0`

## 1.3.0 - 2026-12-28 - 08:02: 2 mudanças
- Barra lateral mantida sempre visível em telas maiores (`>= 720px/dp`)
  - Telas de busca e detalhes exibidas dentro do painel principal
  - Troca de visão pela barra lateral salva e fecha telas sobrepostas
- Atualização sincronizada da versão para `1.3.0`

## 1.2.1 - 2026-12-28 - 07:29: 2 mudanças
- Logo do app adicionada como favicon SVG no `index.html`
- Atualização sincronizada da versão para `1.2.1`

## 1.2.0 - 2026-12-28 - 07:19: 3 mudanças
- Abertura do menu da tarefa ao clicar com botão direito ou tocar e segurar
- Largura reduzida e centralizada (`680px/dp`) nas telas de busca e detalhes
- Atualização sincronizada da versão para `1.2.0`

## 1.1.2 - 2026-12-28 - 07:10: 2 mudanças
- Reorganização da barra lateral em telas maiores
  - Ocultação dos subtítulos de seção (`VISÕES` e `ARQUIVO`)
  - Centralização vertical dos botões de visões
  - Reposicionamento de Arquivadas, Lixeira e Progresso de hoje
- Sincronização garantida entre Web e Android (`v1.1.2`)

## 1.1.1 - 2026-12-28 - 06:55: 2 mudanças
- Largura reduzida e centralizada (`680px/dp`) no conteúdo e compositor em telas maiores
- Correção do cursor sobrepondo letras com sintaxe natural no `index.html`

## 1.1.0 - 2026-12-28 - 06:40: 1 mudança
- Criação da réplica web em arquivo único `index.html` com armazenamento no IndexedDB

## 1.0.1 - 2026-12-28 - 06:15: 3 mudanças
- Confirmação ao concluir tarefa com passos pendentes
  - Opção para cancelar ou concluir tarefa e passos juntos
- Texto centralizado no seletor de aparência em Configurações
- Maior espaçamento entre botões no campo de entrada de tarefas

## 1.0.0 - 2026-12-28 - 05:42: 6 mudanças
- Lançamento do app Android em Java puro com tema Monokai Pro (claro, escuro e automático)
- Entrada de tarefas com linguagem natural
  - Reconhecimento de datas, horários, recorrência, prioridades (`:1`, `:2`, `:3`) e `#tags`
  - Detecção de conflitos de horário e rascunhos
- Visões Hoje, Agendadas, Calendário, Rascunhos, Recorrentes, Arquivadas e Lixeira (30 dias)
- Cartões com deslize horizontal, etapas expansíveis e tela de edição
- Busca global por texto, tags, prioridade e status
- Exportação/importação JSON (v3), notificações locais e layout para tablets
