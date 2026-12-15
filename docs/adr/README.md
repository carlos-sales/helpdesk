# Registros de decisão de arquitetura (ADRs)

Esta pasta guarda as decisões técnicas importantes do HelpDesk: qual era o problema,
quais opções foram consideradas, o que foi escolhido e quais consequências a escolha traz.
Cada ADR é curta, cabe em uma tela e não é editada depois de aceita. Se a decisão mudar,
uma ADR nova a substitui e a antiga passa a apontar para ela.

## Índice

| Nº | Decisão | Status | Data |
| --- | --- | --- | --- |
| [001](adr-001-multi-tenant-por-coluna.md) | Multi-tenant com a coluna `organization_id` em tabelas compartilhadas | Aceita | 2026-12-08 |
| [002](adr-002-chave-primaria-uuid-v7.md) | Chaves primárias UUID v7, geradas pelo Hibernate e pelo PostgreSQL 18 | Aceita | 2026-12-08 |

### Status possíveis

| Status | Significado |
| --- | --- |
| Proposta | Em discussão; ainda não vale para o código |
| Aceita | Em vigor; o código deve segui-la |
| Substituída por ADR-XXX | Não vale mais; a ADR indicada explica o que mudou |
| Descartada | Foi avaliada e recusada; fica registrada para não ser rediscutida |

## Quando escrever uma ADR

Escreva uma ADR quando a decisão:

- for difícil ou cara de desfazer depois (modelo de dados, autenticação, estrutura de pastas);
- tiver alternativas razoáveis que alguém poderia propor no futuro;
- afetar mais de um módulo ou camada do sistema.

Escolhas pequenas e fáceis de mudar, como o nome de uma variável, não precisam de ADR.

## Como criar uma nova ADR

1. Copie o modelo abaixo para um arquivo `adr-NNN-titulo-curto.md`, com o próximo número livre.
2. Preencha as seções e use o status **Proposta** enquanto a decisão estiver em discussão.
3. Abra um pull request; no merge, troque o status para **Aceita**.
4. Acrescente uma linha na tabela do índice acima.
5. Se ela substituir uma ADR anterior, mude o status da antiga para **Substituída por ADR-NNN**.
   Esta é a única alteração permitida numa ADR já aceita.

## Modelo

```markdown
# ADR-NNN: Título que diz a decisão

- Status: Proposta
- Data: AAAA-MM-DD

## Contexto
Qual problema precisa ser resolvido e o que limita a escolha.

## Opções consideradas
1. Opção A: um ponto a favor; um ponto contra.
2. Opção B: um ponto a favor; um ponto contra.

## Decisão
A opção escolhida, numa frase direta, e o motivo principal.

## Consequências
- Positivas: o que fica melhor.
- Negativas: o que fica pior ou mais trabalhoso.
- Ações necessárias: o que o código, os testes ou o processo precisam fazer por causa disso.
```
