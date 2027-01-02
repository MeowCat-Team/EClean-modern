# Permissões

[Voltar ao início](index.md) · [Comandos e menus](Commands.md)

O EClean registra uma permissão independente para cada comando e operação; por padrão, todas são de OP. `eclean.admin` é a permissão administrativa abrangente, compatível com versões antigas, que concede todas as capacidades; `eclean.trash` equivale a abrir a lixeira.

## Dois pontos que costumam causar confusão

**1. Não é possível dar apenas a "pré-visualização" sem a "execução"**

`--preview` exige duas permissões: a permissão do alvo de limpeza correspondente e `eclean.command.clean.preview`. Porém, a mesma permissão de alvo também permite executar a limpeza real diretamente. Por exemplo, se alguém receber `eclean.command.clean.all` e `eclean.command.clean.preview`, poderá tanto pré-visualizar quanto executar `/eclean clean` diretamente.

Se você não quiser que alguém execute limpezas, não conceda a permissão de alvo de limpeza; assim, essa pessoa também não poderá usar `--preview`.

**2. Uma permissão pai não inclui necessariamente todas as permissões filhas**

| Permissão pai | Concede | Não concede |
| --- | --- | --- |
| `eclean.command.clean` | `clean.all`, `clean.entity`, `clean.drop`, `clean.chunk` | `clean.preview`, `clean.trash` |
| `eclean.command.stats` | `stats.self`, `stats.world`, `stats.gui` | — |
| `eclean.command.status` | `status.world`, `status.all` | — |
| `eclean.command.entity` | `entity.self`, `entity.world`, `entity.chunk` | — |
| `eclean.command.top` | `top.entity`, `top.chunk` | — |
| `eclean.command.trash` | `trash.open`, `trash.stats` | — |
| `eclean.command.show` | Abrir o menu de densidade de entidades | `show.teleport`, `show.clean` |

Para ver outro mundo com `stats gui <nome-do-mundo>`, são necessárias `stats.gui` e `stats.world` ao mesmo tempo.

## Conceder permissões a não OPs (exemplo com LuckPerms)

Os comandos abaixo usam o LuckPerms como exemplo; outros plugins de permissão usam os mesmos nós de permissão, apenas com sintaxe de comando diferente. Substitua o nome do grupo pelo seu próprio nome de grupo.

### Grupo de inspeção somente leitura

Pode ver estatísticas, status, rankings, distribuição de entidades, histórico de limpezas e o menu de densidade de entidades, mas não executa limpezas, não teleporta e não exclui:

```text
/lp group inspector permission set eclean.command.stats.self true
/lp group inspector permission set eclean.command.stats.world true
/lp group inspector permission set eclean.command.stats.gui true
/lp group inspector permission set eclean.command.status.world true
/lp group inspector permission set eclean.command.status.all true
/lp group inspector permission set eclean.command.entity.self true
/lp group inspector permission set eclean.command.entity.world true
/lp group inspector permission set eclean.command.entity.chunk true
/lp group inspector permission set eclean.command.top.entity true
/lp group inspector permission set eclean.command.top.chunk true
/lp group inspector permission set eclean.command.show true
/lp group inspector permission set eclean.command.history true
```

`show` só permite abrir o menu de densidade de entidades; o teleporte e a exclusão dentro do menu exigem, respectivamente, `show.teleport` e `show.clean`, que não foram concedidas aqui.

### Grupo de moderadores de plantão

Pode pré-visualizar e executar limpezas e ver histórico e estatísticas:

```text
/lp group moderator permission set eclean.command.clean.all true
/lp group moderator permission set eclean.command.clean.preview true
/lp group moderator permission set eclean.command.history true
/lp group moderator permission set eclean.command.stats.self true
/lp group moderator permission set eclean.command.stats.world true
/lp group moderator permission set eclean.command.stats.gui true
```

Atenção: este grupo pode realmente executar `/eclean clean`, não apenas pré-visualizar. Se quiser abrir apenas um tipo de limpeza, substitua `clean.all` por `clean.drop`, `clean.entity` ou `clean.chunk` conforme o caso.

### Grupo de auxiliares da lixeira

```text
/lp group helper permission set eclean.command.trash.open true
/lp group helper permission set eclean.command.trash.stats true
/lp group helper permission set eclean.alerts true
```

Se quiser permitir esvaziar a lixeira, conceda separadamente `eclean.command.clean.trash`.

### Grupo de administradores

```text
/lp group admin permission set eclean.admin true
```

Ou use diretamente a permissão de OP. `eclean.admin` concede todas as capacidades do EClean.

Após a concessão, você pode pedir ao jogador que digite `/eclean`; a lista de autocompletar mostrará apenas os comandos para os quais ele tem permissão. Também é possível usar o comando de verificação do plugin de permissão para confirmar se o nó está em vigor.

## Tabela geral de nós de permissão

### Limpeza

| Nó de permissão | Operação permitida |
| --- | --- |
| `eclean.command.clean` | Permissão pai: concede permissão de execução para `all`, `entity`, `drop` e `chunk`; não inclui `preview` nem `clean.trash` |
| `eclean.command.clean.all` | Executar a limpeza completa, incluindo `/eclean clean` e `/eclean clean all ...` |
| `eclean.command.clean.entity` | Executar a limpeza de entidades vivas |
| `eclean.command.clean.drop` | Executar a limpeza de itens no chão |
| `eclean.command.clean.chunk` | Executar a limpeza de densidade de entidades |
| `eclean.command.clean.preview` | Usar `--preview`; exige também a permissão do alvo de limpeza correspondente |
| `eclean.command.clean.trash` | Esvaziar a lixeira compartilhada |

### Configuração e manutenção

| Nó de permissão | Operação permitida |
| --- | --- |
| `eclean.command.config` | Exibir, validar e comparar configurações; alternar perfis |
| `eclean.command.reload` | Recarregar a configuração e os arquivos de idioma |
| `eclean.command.debug` | Alternar as mensagens de depuração |

### Estatísticas e consultas

| Nó de permissão | Operação permitida |
| --- | --- |
| `eclean.command.stats` | Permissão pai: concede `stats.self`, `stats.world` e `stats.gui` |
| `eclean.command.stats.self` | Ver estatísticas do mundo atual |
| `eclean.command.stats.world` | Ver estatísticas de um mundo especificado; também é necessária ao usar `stats gui <mundo>` para ver outro mundo |
| `eclean.command.stats.gui` | Abrir o menu de estatísticas |
| `eclean.command.status.world` | Ver o status de um mundo especificado |
| `eclean.command.status.all` | Ver o status de todo o servidor |
| `eclean.command.entity.self` | Consultar a distribuição de entidades no mundo atual |
| `eclean.command.entity.world` | Consultar a distribuição de entidades em um mundo especificado |
| `eclean.command.entity.chunk` | Consultar detalhes de entidades em um chunk especificado |
| `eclean.command.players` | Ver as coordenadas dos jogadores online |
| `eclean.command.top.entity` | Ver o ranking de tipos de entidade |
| `eclean.command.top.chunk` | Ver o ranking de chunks |
| `eclean.command.history` | Ver o histórico de limpezas |

### Menus, teleporte e lixeira

| Nó de permissão | Operação permitida |
| --- | --- |
| `eclean.command.show` | Abrir o menu de estatísticas de densidade de entidades |
| `eclean.command.show.teleport` | Teleportar pelo menu de densidade de entidades |
| `eclean.command.show.clean` | Excluir entidades pelo menu de densidade de entidades |
| `eclean.command.teleport` | Teleportar com `/eclean tp` |
| `eclean.command.trash` | Permissão pai: concede `trash.open` e `trash.stats` |
| `eclean.command.trash.open` | Abrir a lixeira compartilhada; alias legado `eclean.trash` |
| `eclean.command.trash.stats` | Ver estatísticas da lixeira |
| `eclean.trash` | Permissão de compatibilidade legada, equivalente a `eclean.command.trash.open` |
| `eclean.alerts` | Receber avisos automáticos do plugin (alertas de quantidade de entidades e alertas de densidade) |

### Outros

| Nó de permissão | Operação permitida |
| --- | --- |
| `eclean.admin` | Permissão administrativa abrangente, compatível com versões antigas, que concede todas as capacidades |
| `eclean.network.config` | Usar comandos de configuração do proxy Velocity; o console do proxy está sempre disponível |

Os aliases legados continuam compatíveis, por exemplo `eclean.clean.*`, `eclean.stats`, `eclean.history` etc.; em configurações novas, recomenda-se usar apenas os nós canônicos da tabela acima.

## Diferenças entre plataformas

- **Paper / Folia**: usam permissões Bukkit padrão. Quando um plugin de permissão revoga explicitamente uma capacidade (inclusive por sua permissão pai ou por um alias de compatibilidade), a negação tem prioridade sobre concessões de outros aliases, da permissão pai ou de `eclean.admin`; a negação padrão a jogadores não OP sem autorização não impede a concessão individual de uma permissão folha.
- **Fabric**: exige nível de OP 2 por padrão; o identificador nativo de permissão converte o primeiro ponto em dois-pontos, por exemplo `eclean:command.clean.all`, `eclean:admin`, e os aliases de compatibilidade seguem a mesma regra.
- **NeoForge**: registra os nós de permissão com pontos na PermissionAPI nativa. O manipulador padrão aceita nível de OP 2, além de concessões por nó pai, aliases de compatibilidade e `eclean.admin`. O valor booleano retornado por um manipulador de permissão personalizado para a capacidade atual é o resultado final; o EClean não contorna um `false` com seus próprios fallbacks. Nas versões 26.3 / 26.4, defina `permissionHandler` em `config/neoforge-synced.toml`; nas versões 26.1.2 / 26.2, defina em `<diretório-do-mundo>/serverconfig/neoforge-server.toml`.
- **Velocity**: `eclean.network.config` permite usar comandos de configuração do proxy; permissões de servidores backend não concedem permissões no proxy.

## Como investigar permissões que não funcionam

1. Confirme a forma do nó de permissão na plataforma: Paper / NeoForge usam nós com pontos, Fabric usa a forma com dois-pontos e Velocity usa permissões do proxy.
2. Confirme que não há revogação explícita (no Paper / Fabric, a negação tem prioridade sobre outras concessões).
3. Verifique se faltou alguma permissão adicional: `--preview` exige `clean.preview`; o menu de estatísticas entre mundos exige `stats.gui` + `stats.world`; o teleporte e a exclusão no menu exigem `show.teleport` / `show.clean`.
4. Se uma permissão pai foi concedida, confirme que ela realmente inclui a permissão filha desejada, por exemplo `eclean.command.clean` não inclui `clean.preview`.
5. Após alterar o plugin de permissão, confirme que as alterações foram salvas e peça ao jogador que verifique novamente; use a lista de autocompletar de `/eclean` ou o comando de verificação do plugin de permissão para confirmar o resultado.
6. No NeoForge com um manipulador de permissão personalizado, confirme que ele retornou `true` para a capacidade, e não apenas o resultado do nó pai.

## Próximos passos

- Comandos e argumentos: [Comandos e menus](Commands.md)
- Campos de configuração e exemplos: [Configuração](Configuration.md)
- Placeholders: [Placeholders do PlaceholderAPI](Placeholders.md)
