# Sintaxe em Linguagem Natural

O campo de entrada de tarefas interpreta datas, horários, recorrências, prioridades, tags e etapas enquanto você digita, destacando cada token com cores do tema Monokai Pro.

---

## Prioridades

Use `:1`, `:2` ou `:3` (inline ou combinados em um prefixo):

| Token | Prioridade |
| :--- | :--- |
| `:1` | Baixa |
| `:2` | Média |
| `:3` | Alta |

---

## Tags e Rascunhos

- **Tag:** `#nome` (suporta letras, números, `_` e `-`, até 40 caracteres). Exemplo: `#trabalho`, `#casa`, `#compras_mes`.
- **Rascunho:** use `!` no início para salvar a tarefa diretamente na visão **Rascunhos**.

Tokens podem ser combinados no início da frase, por exemplo:

```text
! :3 #trabalho Revisar proposta comercial
```

---

## Etapas em linha (checklist)

Escreva itens numerados para gerar etapas automaticamente:

```text
Preparar café da manhã 1. Comprar pão, 2. Passar café, 3. Cortar frutas
```

---

## Datas e horários

As palavras que criam o agendamento **permanecem no título da tarefa** e são **atualizadas automaticamente** conforme o tempo passa (nos cartões a cada 30 segundos, widgets, notificações e alertas de conflito):

- `Ir ao médico daqui 5 dias` → `Ir ao médico daqui 3 dias` → `Ir ao médico amanhã` → `Ir ao médico hoje` → `Ir ao médico ontem` → `Ir ao médico há X dias`
- `Ir comprar leite daqui 3 horas` → `Ir comprar leite daqui 1 hora` → `Ir comprar leite daqui 30 minutos` → `Ir comprar leite agora` → `Ir comprar leite há X min`
- `Fazer X amanhã em Y` → `Fazer X hoje em Y`

Exemplos reconhecidos:

- `Reunião amanhã às 14h`, `às 10 e meia`, `meio-dia e meia`, `no almoço`, `fim da tarde`, `fim da noite`, `hoje cedo`, `amanhã cedo`
- `Ir ao médico em 20 dias`, `daqui 5 dias`, `dentro de 2 horas`, `daqui meia hora`, `daqui uma hora e meia`, `daqui a pouco`, `logo mais`, `mais tarde`, `agora mesmo`
- `Consulta hoje às 9:30`, `esta noite`, `próxima semana`, `próximo mês`, `próximo ano`, `meio da semana/mês/ano`, `último dia do mês`
- `Pagar conta dia 15`, `dia 15 do próximo mês`, `25-12`, `2027-01-20`, `esse fds`, `2a-feira`
- `Entregar relatório sexta-feira`, `para segunda`, `próxima terça`

Quando duas tarefas coincidem no mesmo horário, o app sinaliza conflito automaticamente.

---

## Recorrência

Exemplos de expressões reconhecidas:

| Expressão | Regra gerada |
| :--- | :--- |
| `todos os dias`, `todo santo dia`, `cada dia`, `diariamente`, `1x por dia` | Diária (a cada 1 dia) |
| `dia sim dia não` | A cada 2 dias |
| `semana sim semana não` | A cada 2 semanas |
| `a cada 3 dias`, `de 2 em 2 dias` (aceita números por extenso) | Personalizada com intervalo `N` |
| `quinzenalmente`, `bimestralmente`, `trimestralmente`, `semestralmente` | A cada 15 dias / 2 / 3 / 6 meses |
| `toda seg, qua e sex`, `toda 2a-feira`, `de segunda a sábado` | Semanal no(s) dia(s) informado(s) |
| `todo fds`, `aos sábados e domingos` | Fins de semana |
| `semanalmente`, `toda semana`, `1x por semana` | Semanal |
| `todo dia 10`, `dia 10 de todo mês` | Mensal no dia 10 |
| `mensalmente`, `todo mês`, `1x por mês` | Mensal |
| `anualmente`, `todo ano`, `1x por ano` | Anual |
| `todo natal`, `todo reveillon`, `toda páscoa`, `todo são joão` | Anual na data comemorativa/feriado |
| Início/fim/primeiro/último dia de semana, mês ou ano | Âncora automática (ex.: seg/sex, dia 1/31) |

---

## Feriados e exceções

O app reconhece os feriados nacionais do Brasil (fixos e móveis, como Carnaval, Sexta-feira Santa, Páscoa e Corpus Christi) e datas comemorativas como Quarta-feira de Cinzas, São João / Festa Junina (`24/06`), Véspera de Natal (`24/12`), Réveillon (`31/12`) e `7 de setembro`.

- **Agendar em um feriado/data festiva (destaque em roxo):**
  - `Ir à praia no reveillon`
  - `Almoço em família na páscoa`
  - `Viagem em tiradentes`
  - `Festa junina às 19h`
- **Ignorar feriados ou datas em recorrências (destaque em laranja):**
  - `Ir ao crossfit toda seg, qua e sex, menos nos feriados`
  - `Reunião semanal toda segunda, exceto natal`
  - `Estudar todos os dias, com exceção de domingo`
  - `Revisão diária, a não ser dia 25/12`

---

## Exemplo completo

```text
:3 #saude Consulta odontológica amanhã às 14h 1. Levar exames, 2. Chegar 10 min antes
```

Esse texto cria uma tarefa de prioridade **alta**, tag **saude**, título **Consulta odontológica amanhã às 14h** (que vira **Consulta odontológica hoje às 14h** no dia seguinte), agendada para **amanhã às 14:00**, com **2 etapas** de checklist.
