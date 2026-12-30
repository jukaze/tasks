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

Exemplos reconhecidos:

- `Reunião amanhã às 14h`
- `Consulta hoje às 9:30`
- `Pagar conta dia 15`
- `Entregar relatório sexta-feira`

Quando duas tarefas coincidem no mesmo horário, o app sinaliza conflito automaticamente.

---

## Recorrência

Exemplos de expressões reconhecidas:

| Expressão | Regra gerada |
| :--- | :--- |
| `todos os dias`, `todo dia`, `diariamente`, `por dia` | Diária (a cada 1 dia) |
| `a cada 3 dias` / `semanas` / `meses` / `anos` | Personalizada com intervalo `N` |
| `toda seg, qua e sex` / `toda segunda e quarta` | Semanal no(s) dia(s) informado(s) (suporta abreviações) |
| `semanalmente`, `toda semana`, `por semana` | Semanal |
| `todo dia 10` | Mensal no dia 10 |
| `mensalmente`, `todo mês`, `por mês` | Mensal |
| `anualmente`, `todo ano`, `por ano` | Anual |
| `todo natal`, `todo reveillon`, `toda páscoa` | Anual na data comemorativa/feriado |
| Início/fim de semana, mês ou ano | Âncora automática (ex.: seg/sex, dia 1/31) |

---

## Feriados e exceções

O app reconhece os feriados nacionais do Brasil (fixos e móveis, como Carnaval, Sexta-feira Santa, Páscoa e Corpus Christi) e datas comemorativas como Réveillon (`31/12`) e Véspera de Natal (`24/12`).

- **Agendar em um feriado/data festiva (destaque em roxo):**
  - `Ir à praia no reveillon`
  - `Almoço em família na páscoa`
  - `Viagem em tiradentes`
- **Ignorar feriados ou datas em recorrências (destaque em laranja):**
  - `Ir ao crossfit toda seg, qua e sex, menos nos feriados`
  - `Reunião semanal toda segunda, exceto natal`
  - `Estudar todos os dias, exceto domingo`
  - `Revisão diária, menos dia 25/12`

---

## Exemplo completo

```text
:3 #saude Consulta odontológica amanhã às 14h 1. Levar exames, 2. Chegar 10 min antes
```

Esse texto cria uma tarefa de prioridade **alta**, tag **saude**, agendada para **amanhã às 14:00**, com **2 etapas** de checklist.
