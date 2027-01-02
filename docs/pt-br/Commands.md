# Comandos e menus

[Voltar ao início](index.md) · [Configuração](Configuration.md)

O comando principal dos servidores backend é `/eclean`, com o alias `/ecl`. Se `/ecl` conflitar com outro plugin, use `/eclean`. Todos os comandos exigem permissão de OP por padrão; para os nós de permissão completos, consulte [Permissões](Permissions.md).

## Comece por estes três

| Comando | Quando usar | Descrição |
| --- | --- | --- |
| `/eclean clean --preview` | Depois de alterar as regras, antes de ir ao ar | Apenas contabiliza os objetos que seriam removidos; não remove entidades, não grava histórico e não altera a contagem regressiva |
| `/eclean clean` | Para executar imediatamente após confirmar as regras | Não exibe aviso prévio; remove diretamente e continua sujeito às chaves dos módulos e às restrições de mundo |
| `/eclean reload` | Depois de alterar a configuração | Valida e aplica a configuração e os arquivos de idioma; em caso de falha, mantém a última configuração válida e a limpeza agendada reinicia a contagem |

## Verifique primeiro depois de alterar a configuração

| Comando | Função |
| --- | --- |
| `/eclean config show` | Exibe o perfil atual e os caminhos dos arquivos de configuração |
| `/eclean config validate` | Verifica apenas o perfil atual e os arquivos de idioma no disco, sem aplicar alterações |
| `/eclean config diff` | Mostra as diferenças entre os arquivos de configuração e a configuração em vigor, sem recarregar |
| `/eclean config effective [nome-do-mundo]` | Exibe as regras em vigor, as substituições por mundo e suas origens |
| `/eclean config profile <normal\|dev>` | Alterna o perfil e recarrega imediatamente |
| `/eclean reload` | Recarrega os arquivos de configuração e de idioma |

`/eclean config` sem subcomando equivale a `show`. `validate` não migra, não cria arquivos nem ativa serviços; `diff` apenas mostra diferenças e não aplica alterações. Alternar de perfil substitui todo o conjunto de regras de limpeza, e os dois perfis não herdam um do outro.

## Ver como o servidor está agora

| Comando | Função |
| --- | --- |
| `/eclean stats` | Exibe estatísticas de entidades e chunks do mundo atual (somente jogadores) |
| `/eclean stats <nome-do-mundo>` | Exibe estatísticas do mundo especificado (também disponível no console) |
| `/eclean stats gui [nome-do-mundo]` | Abre o menu de estatísticas (somente jogadores) |
| `/eclean status all` | Exibe o status de todos os mundos do servidor |
| `/eclean status <nome-do-mundo>` | Exibe o status de um único mundo |
| `/eclean top entity [quantidade] [nome-do-mundo]` | Exibe os tipos com mais entidades |
| `/eclean top chunk [quantidade] [nome-do-mundo]` | Exibe os chunks com mais entidades |
| `/eclean entity <tipo-de-entidade> [nome-do-mundo] [quantidade-mínima]` | Exibe a distribuição desse tipo por chunk, mostrando apenas chunks com quantidade estritamente maior que a mínima; o padrão da quantidade mínima é 0 |
| `/eclean entity <tipo-de-entidade> <nome-do-mundo> <chunkX> <chunkZ>` | Exibe as coordenadas das entidades desse tipo no chunk especificado |
| `/eclean players` | Exibe os jogadores online e suas coordenadas |
| `/eclean show` | Abre o menu de estatísticas de densidade de entidades (somente jogadores) |
| `/eclean history [quantidade]` | Exibe os registros de limpeza recentes; padrão de 10, máximo de 100 |
| `/eclean debug` | Alterna as mensagens de depuração |
| `/eclean tp <nome-do-mundo> <x> <y> <z>` | Teleporta para as coordenadas especificadas (somente jogadores) |

Alguns exemplos:

```text
/eclean stats world_nether
/eclean top entity 10 world
/eclean entity ZOMBIE world 20
/eclean entity ZOMBIE world 0 0
/eclean history 20
```

- A ordem dos argumentos de `top` é fixa: "tipo → quantidade → mundo". Ao especificar um mundo, a quantidade deve vir antes; o intervalo é 1–100, com padrão 10. Um mundo desconhecido gera um erro explícito.
- Em `entity`, tipos vanilla usam nomes como `ZOMBIE`; tipos de mod usam `namespace:caminho` em maiúsculas, por exemplo `EXAMPLE:CUSTOM_MOB`. Tanto o tipo de entidade quanto o nome do mundo podem ser autocompletados com Tab.
- Para ver outro mundo com `stats gui <nome-do-mundo>`, além de `eclean.command.stats.gui`, também é necessária a permissão `eclean.command.stats.world`.

## Pré-visualizar e executar a limpeza

| Comando | Escopo da limpeza |
| --- | --- |
| `/eclean clean` ou `/eclean clean all` | Todos os mundos e todos os módulos de limpeza (itens no chão, entidades vivas e densidade de entidades); **não** esvazia a lixeira |
| `/eclean clean all <nome-do-mundo> [--preview]` | Todos os módulos de limpeza do mundo especificado |
| `/eclean clean drop [nome-do-mundo] [--preview]` | Remove apenas itens no chão |
| `/eclean clean entity [nome-do-mundo] [--preview]` | Remove apenas entidades vivas |
| `/eclean clean chunk [nome-do-mundo] [--preview]` | Remove apenas entidades em excesso de densidade |
| `/eclean clean trash [--preview]` | Esvazia a lixeira compartilhada; com `--preview`, apenas exibe a quantidade de itens a serem descartados |

- `--preview` pode ser colocado em qualquer posição após `clean` e não diferencia maiúsculas de minúsculas; qualquer `--preview` exige `eclean.command.clean.preview` e também a permissão do alvo de limpeza correspondente.
- Os subcomandos aceitam abreviações pela primeira letra: `all`=`a`, `entity`=`e`, `drop`=`d`, `chunk`=`c`, `trash`=`t`. Por exemplo, `/eclean clean d --preview`.
- Ao especificar um mundo, é obrigatório usar a forma `clean all <mundo>`, `clean drop <mundo>` etc.; não é possível omitir `all`/`drop`/`entity`/`chunk`.
- A limpeza automática e todos os `/eclean clean ...` (incluindo mundo especificado e `--preview`) obedecem ao `enabled`, ao `disabledWorlds` e ao `perWorld.worlds.<mundo>.enabled` do módulo correspondente. Especificar um mundo não contorna essas restrições; com o módulo desativado, a limpeza manual também não remove os objetos correspondentes.
- `--preview` contabiliza os objetos selecionados pelas regras reais, sem atualizar a contagem da última limpeza, o histórico ou a contagem regressiva, e sem transmitir a mensagem de limpeza concluída nem os alertas de densidade.
- `cleanup.cleanWhenNoPlayers: false` restringe apenas a limpeza automática sem jogadores online; administradores ainda podem executar a limpeza manualmente por comando.
- `/eclean clean` e `/eclean clean entity|drop|chunk` são executados imediatamente, sem aguardar aviso prévio nem contagem regressiva.

## Lixeira

| Comando | Função |
| --- | --- |
| `/eclean trash` ou `/eclean trash open` | Abre a lixeira compartilhada (somente jogadores; exige a lixeira ativada) |
| `/eclean trash stats` | Exibe o tipo, a quantidade e o tempo restante de cada entrada agregada |
| `/eclean clean trash [--preview]` | Esvazia a lixeira compartilhada; a pré-visualização exibe apenas a quantidade a ser descartada |

A limpeza de itens no chão só envia os itens para a lixeira quando `trashcan.enabled` e `trashcan.collectFromDropCleanup` estão ativados; desativar qualquer um deles significa excluir diretamente. A recuperação preserva a quantidade completa e os metadados dos itens; em caso de falha na recuperação, a entidade original é mantida. A lixeira usa armazenamento em memória e o conteúdo não é preservado após reiniciar.

Operações no menu da lixeira:

- As cinco primeiras linhas são itens; a sexta linha contém os controles de paginação, categoria, ordenação e busca.
- Arrastar para a parte superior, trocar itens com as teclas numéricas e clicar duas vezes para agrupar não transferem os itens exibidos.
- No próprio inventário, na parte inferior: botão esquerdo guarda um item, botão direito guarda metade e Shift + botão esquerdo guarda a pilha inteira.
- Clique na bússola para abrir a caixa de busca privada e digite o nome do item vanilla no idioma do jogo (por exemplo, `diamante`), o nome em inglês ou o ID (por exemplo, `minecraft:diamond`). A busca abrange os tipos de item atualmente na lixeira.
- Quando há várias correspondências, é possível clicar para escolher; sem correspondências, são sugeridas grafias próximas, sem aplicar a correção automaticamente. Pressione Esc ou clique em "Voltar à lixeira" para sair; o filtro atual é mantido. Com um filtro ativo, clique com o botão esquerdo na bússola para limpá-lo e com o botão direito para editá-lo novamente.
- O Paper 1.21.5–1.21.6 não tem a Paper Dialog API e usa entrada privada em bigorna e menu de sugestões em baú; na bigorna, clique no slot de saída para enviar.
- A busca não lê nem envia o chat e não exige pacote de recursos.

"Sem expiração por tempo" só se aplica ao processo atual do servidor e não garante recuperação após reiniciar; a mesclagem de novos itens em uma entrada antiga não estende o prazo de expiração dessa entrada.

## Menus e recuperação

### Menu de densidade de entidades

`/eclean show` abre o menu de estatísticas de densidade de entidades. Clicar com o botão direito primeiro pré-visualiza, mostrando chunks, tipos de entidade, quantidade estimada de remoção e quantidade preservada; a execução só ocorre após confirmação em até 30 segundos.

- Compartilha as regras e as chaves de mundo com a limpeza automática de densidade; objetos protegidos e dentro dos limites são preservados.
- Se a configuração mudar antes da confirmação, é necessário pré-visualizar novamente; entidades que surgirem depois não entram no escopo de exclusão desta operação.
- As operações de teleporte e exclusão no menu verificam, respectivamente, `eclean.command.show.teleport` e `eclean.command.show.clean`.

### Menu de estatísticas e cliques no chat

- O menu de estatísticas aceita paginação.
- Em `/eclean stats`, os tipos de entidade são clicáveis e mostram a distribuição desse tipo por chunk.
- Em `/eclean entity`, as linhas de chunk são clicáveis e mostram todas as entidades desse tipo no chunk.
- As coordenadas das entidades são clicáveis e levam ao teleporte direto, sujeito à verificação da permissão correspondente.
- O menu de estatísticas entre mundos exige `eclean.command.stats.gui` e `eclean.command.stats.world`; a distribuição de entidades, os detalhes de chunk e o teleporte no menu verificam cada um sua permissão correspondente.
- O teleporte comum e o teleporte pelo menu aguardam o resultado real da plataforma; em caso de falha, não informam sucesso. A opção de teleporte temporário permanece ativa durante a sessão atual do menu; ao fechar e reabrir o menu, volta ao padrão desativado.
- O Folia não permite desativar plugins a quente; desligue o servidor antes de substituir o plugin. O teleporte temporário inicia a contagem regressiva após o teleporte bem-sucedido; ao sair, a tentativa de retorno ocorre no próximo login dentro do mesmo processo do servidor; a posição de retorno não é preservada entre reinicializações do servidor.

## Histórico de limpezas

`/eclean history [quantidade]` exibe os registros recentes; o padrão é 10 e o intervalo é 1–100.

O histórico é registrado conforme os "mundos e módulos efetivamente executados" e inclui origem, operador, escopo, versão da configuração, tempo gasto, número real de remoções, número de falhas de remoção, número de chunks ignorados e marca de interrupção da execução. As origens automática, por comando e por menu compartilham o registro; solicitações simultâneas mescladas registram apenas uma execução real; a pré-visualização não entra no histórico.

Todas as contagens de remoção de entidades são por entidade (uma pilha de itens no chão conta como uma entidade), enquanto as quantidades da lixeira são contadas por itens. O histórico mantém no máximo 100 registros, e os registros e contadores acumulados são redefinidos após reiniciar.

## Perguntas frequentes

**"Você não tem permissão para usar este comando"**

Verifique primeiro o nó de permissão correspondente; por padrão, apenas OPs têm permissão. `--preview` exige `eclean.command.clean.preview` além da permissão do alvo de limpeza. `eclean.admin` concede todas as capacidades. Consulte [Permissões](Permissions.md).

**"Não existe um mundo chamado xxx"**

Paper / Folia / Purpur usam o nome da pasta do mundo; Fabric / NeoForge usam o ID da dimensão, por exemplo `minecraft:overworld`. O nome do mundo diferencia maiúsculas de minúsculas; recomenda-se usar Tab para autocompletar. Ao especificar um mundo em `top`, a quantidade também deve vir antes, por exemplo `/eclean top entity 10 world`.

**"A contagem de `--preview` é 0"**

Pode ser que o módulo não esteja ativado, que o mundo tenha sido excluído por `disabledWorlds` ou por `perWorld.worlds.<mundo>.enabled: false`, que `matchers` de `remove-matching` esteja vazio ou que não haja entidades carregadas que atendam aos critérios. Primeiro confirme as regras em vigor com `/eclean config effective <mundo>`.

**"Executei `clean`, mas nada foi removido"**

Primeiro confirme que o `enabled` do módulo, a chave do mundo e `perWorld` não excluem esse mundo; depois confirme que `/eclean reload` foi executado após alterar a configuração. Use `/eclean clean --preview` para ver quantos objetos as regras realmente selecionam.

**"`/ecl` não funciona"**

Pode haver conflito com outro plugin; use `/eclean`.

**"A contagem regressiva mudou após o reload"**

`/eclean reload` reinicia a contagem da limpeza agendada; esse é o comportamento esperado.

**"A lixeira ou o histórico desapareceram após reiniciar"**

A lixeira e o histórico usam armazenamento em memória e não são preservados entre reinicializações do servidor; esse é o comportamento atual, não um erro de configuração.

**"O console não consegue executar alguns comandos"**

`/eclean stats` (sem nome de mundo), `/eclean stats gui`, `/eclean trash open`, `/eclean show` e `/eclean tp` só podem ser executados por jogadores. O console pode usar outros comandos com parâmetro de mundo, como `/eclean stats <nome-do-mundo>`.

## Próximos passos

- Campos, valores padrão e exemplo completo: [Configuração](Configuration.md)
- Nós de permissão e modelos de cargo: [Permissões](Permissions.md)
- Lista de placeholders: [Placeholders do PlaceholderAPI](Placeholders.md)
- Configuração centralizada no proxy: [Configuração centralizada do Velocity](Velocity.md)
