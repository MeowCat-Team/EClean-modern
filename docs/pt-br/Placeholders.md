# Placeholders do PlaceholderAPI

[Voltar ao início](index.md) · [Configuração](Configuration.md)

Os placeholders abaixo podem ser usados no Paper, Folia e Purpur após instalar o PlaceholderAPI e ativar `advanced.papi.enabled`. O padrão de `advanced.papi.enabled` é `true`, então normalmente basta instalar o PlaceholderAPI. O EClean não registra esses placeholders no Velocity, Fabric ou NeoForge.

## Como usar

Coloque o placeholder em qualquer texto compatível com o PlaceholderAPI, por exemplo no header/footer do TAB, no texto das linhas de um plugin de placar ou em texto de holograma. Os exemplos abaixo são apenas textos; o formato de configuração específico depende do plugin correspondente:

```text
&6Próxima limpeza: &f%eclean_before_next_formatted%
&7Entidades no servidor: &f%eclean_total_entities%
&7Chunks carregados no servidor: &f%eclean_total_chunks%
&7Itens na lixeira: &f%eclean_trashcan_total%
&7Última limpeza de itens no chão: &f%eclean_last_drop%
```

Você pode testar com o comando de análise nativo do PlaceholderAPI, por exemplo:

```text
/papi parse me %eclean_total_entities%
```

## Lista de placeholders

| Placeholder | Significado | Descrição |
| --- | --- | --- |
| `%eclean_before_next%` / `%eclean_next_clean%` | Segundos até a próxima limpeza agendada | Os dois nomes são equivalentes; com vários mundos, considera-se a mais próxima |
| `%eclean_before_next_formatted%` / `%eclean_next_clean_formatted%` | Tempo restante formatado | O formato segue o idioma do cliente do jogador; sem contexto de jogador, usa o idioma do servidor |
| `%eclean_last_drop%` | Número de entidades realmente removidas pela última solicitação de limpeza de itens no chão concluída | Em solicitações para todo o servidor, é a soma de todos os mundos; uma pilha de itens no chão conta como uma entidade; a pré-visualização não atualiza |
| `%eclean_last_living%` | Número de entidades realmente removidas pela última solicitação de limpeza de entidades vivas concluída | Em solicitações para todo o servidor, é a soma de todos os mundos; a pré-visualização não atualiza |
| `%eclean_last_chunk%` | Número de entidades realmente removidas pela última solicitação de limpeza de densidade concluída ou pelo menu de densidade de entidades | Em solicitações para todo o servidor, é a soma de todos os mundos; a pré-visualização não atualiza |
| `%eclean_trashcan_countdown%` | Segundos restantes da entrada que expira primeiro | 0 quando a lixeira está vazia ou todas as entradas não expiram por tempo |
| `%eclean_trashcan_countdown_formatted%` | Contagem regressiva formatada da lixeira | O formato segue o idioma do cliente do jogador |
| `%eclean_trashcan_entries%` | Número de entradas da lixeira | Número de entradas após a mesclagem, não o total de itens |
| `%eclean_trashcan_total%` | Total de itens na lixeira | Soma das quantidades de todos os itens nas entradas mescladas |
| `%eclean_total_entities%` | Total de entidades no servidor | Proveniente do cache de chunks carregados |
| `%eclean_total_chunks%` | Total de chunks carregados no servidor | Proveniente do cache de chunks carregados |
| `%eclean_world_<nome-do-mundo>_entities%` | Total de entidades no mundo especificado | O nome do mundo diferencia maiúsculas de minúsculas; sem cache para esse mundo, não retorna conteúdo |
| `%eclean_last_clean_time%` | Horário de término da última execução com registro de auditoria | Formato `yyyy-MM-dd HH:mm:ss`; sem registro, não retorna conteúdo; pode ser um registro com zero remoções ou com falha |
| `%eclean_last_removal_time%` | Horário da última remoção real de entidades | Mesmo formato; sem registro de remoção, não retorna conteúdo |
| `%eclean_total_removed_entities%` | Número acumulado de entidades realmente removidas neste processo | Não inclui a quantidade de itens ao esvaziar a lixeira; é redefinido ao reiniciar |
| `%eclean_history_count%` | Número de registros de histórico atualmente mantidos | Máximo de 100; é redefinido ao reiniciar |

## Critérios de contagem e atualização

- `total_entities`, `total_chunks` e `world_*_entities` vêm do cache de estatísticas dos chunks carregados, atualizado a cada 10 segundos; o total é 0 até a primeira varredura ser concluída. Solicitações de placeholder não disparam varredura de mundo nem carregamento de chunks.
- O nome do mundo mantém maiúsculas e minúsculas; o nome em `%eclean_world_<nome-do-mundo>_entities%` deve coincidir com o nome do mundo no servidor.
- Se as estatísticas encontrarem um chunk descarregado ou uma falha de tarefa, reportam falha de coleta e mantêm o último cache completo.
- `last_drop`, `last_living` e `last_chunk` são atualizados após a conclusão da limpeza real; a pré-visualização não atualiza. Em solicitações de limpeza para todo o servidor, o valor é a soma de todos os mundos.
- O número de entradas, o total de itens e a contagem regressiva da lixeira vêm da lixeira atualmente em memória; a mesclagem de novos itens não estende o prazo de expiração das entradas existentes.
- O histórico e o contador acumulado de remoções são redefinidos após reiniciar, e o histórico mantém no máximo 100 registros.
- `last_clean_time` e `last_removal_time` usam o fuso horário local do servidor, com formato fixo `yyyy-MM-dd HH:mm:ss`.

## Tempo e idioma

Durações formatadas (`*_formatted` e a contagem regressiva da lixeira) usam preferencialmente o idioma do cliente do jogador online associado ao placeholder; sem contexto de jogador ou sem o idioma correspondente, usa o idioma configurado no servidor. O prazo de expiração da lixeira é calculado por entrada, e a mesclagem de novos itens não estende o prazo de expiração das entradas existentes.

O conteúdo da lixeira, o histórico e o contador acumulado de remoções são redefinidos após reiniciar o servidor. `last_clean_time` e `last_removal_time` também vêm do histórico em memória e ficam vazios após reiniciar.

## Como investigar se não aparecem ou ficam sempre em 0

1. Confirme que a plataforma é Paper, Folia ou Purpur; Velocity, Fabric e NeoForge não registram esses placeholders.
2. Confirme que o PlaceholderAPI está instalado e ativado no servidor e que a extensão do EClean foi registrada.
3. Verifique se `advanced.papi.enabled` na configuração é `true`; se foi alterado manualmente para `false`, volte para `true` e execute `/eclean reload`.
4. Confira a grafia do placeholder, prestando atenção ao prefixo `%eclean_` e ao `%` final. Teste individualmente com `/papi parse me <placeholder>`.
5. `total_entities` e `total_chunks` são 0 até a primeira varredura ser concluída; aguarde um pouco após iniciar e consulte novamente.
6. `world_<nome-do-mundo>_entities` não retorna conteúdo quando o mundo correspondente não é encontrado; confirme se maiúsculas e minúsculas do nome estão corretas.
7. Após reiniciar, é esperado que o histórico, o contador acumulado de remoções e os horários recentes fiquem vazios ou em 0; o conteúdo da lixeira também não é preservado entre reinicializações.
8. Se `last_drop`, `last_living` e `last_chunk` estiverem em 0, primeiro confirme que o módulo correspondente está ativado, que o mundo não foi excluído e que houve uma limpeza real, e não apenas `--preview`.

## Próximos passos

- Comandos e menus: [Comandos e menus](Commands.md)
- Campos de configuração e exemplo completo: [Configuração](Configuration.md)
- Nós de permissão: [Permissões](Permissions.md)
