# Configuração

[Voltar ao início](index.md) · [Comandos e menus](Commands.md)

Esta página aborda três pontos: onde estão os arquivos de configuração, o que significa cada campo e como confirmar que as alterações entraram em vigor. Para o uso completo dos comandos, consulte [Comandos e menus](Commands.md).

## O que acontece por padrão

Com o EClean instalado e sem alterar nenhuma configuração, o perfil `normal` tem o seguinte efeito:

| Módulo | Padrão do template | Efeito real |
| --- | --- | --- |
| `drop` | `enabled: true`, `mode: keep-matching`, `matchers: []` | Remove todos os itens no chão desprotegidos |
| `living` | `enabled: true`, `mode: remove-matching`, `matchers: []` | Não remove nenhuma entidade viva |
| `chunkDensity` | `enabled: true`, `entityLimits: {}` | Não remove entidades |
| `trashcan` | `enabled: true`, `clearIntervalSeconds: 600` | Recupera itens no chão removidos; as entradas são mantidas por 600 segundos; o conteúdo é perdido ao reiniciar |

> **Atenção:** `drop.mode: keep-matching` com `matchers: []` não significa "não limpar nada", e sim "não manter nenhum item no chão desprotegido". Por padrão, `protectEnchanted`, `protectLore` e `protectWrittenBook` são todos `false`, portanto itens encantados, itens com lore e livros escritos também são removidos (por padrão, eles entram primeiro na lixeira). Antes de colocar em produção, execute `/eclean clean --preview`.

## Onde ficam os arquivos de configuração

Os caminhos da tabela abaixo são relativos ao diretório de dados do EClean no servidor:

| Plataforma | Diretório de dados | Arquivo de configuração padrão |
| --- | --- | --- |
| Paper / Folia / Purpur | `plugins/EClean-Modern/` | `config/normal/config.yml` |
| Fabric / NeoForge | `config/eclean/` | `config/normal/config.yml` |
| Proxy Velocity | `plugins/eclean/config-sync/` | Consulte [Configuração centralizada do Velocity](Velocity.md) |

O `config.yml` na raiz do diretório de dados serve apenas para escolher o perfil:

```yaml
profile: normal
```

- `normal` (padrão): arquivo único `config/normal/config.yml`, adequado para a maioria dos servidores. Também é possível incluir nele uma seção `advanced` opcional.
- `dev`: dividido em vários arquivos por funcionalidade, para administradores que desejam ver todos os campos. Não é um modo de desenvolvimento/teste e não relaxa nenhuma proteção de limpeza.

Correspondência de arquivos do `dev`:

| Arquivo | Conteúdo |
| --- | --- |
| `config/dev/config.yml` | `global` |
| `config/dev/cleanup.yml` | `cleanup` |
| `config/dev/drop.yml` | `drop` |
| `config/dev/living.yml` | `living` |
| `config/dev/chunk-density.yml` | `chunkDensity` |
| `config/dev/trashcan.yml` | `trashcan` |
| `config/dev/per-world.yml` | `perWorld` |
| `config/dev/advanced.yml` | `advanced` |

Os dois perfis oferecem o mesmo conjunto completo de campos e não herdam um do outro. Alternar de perfil substitui todo o conjunto de regras de limpeza.

Formas de alternar:

- Edite `profile: normal|dev` no `config.yml` da raiz e reinicie; ou
- Execute `/eclean config profile normal|dev` para alternar imediatamente e fazer hot reload.

Comandos de verificação comuns:

| Comando | Função |
| --- | --- |
| `/eclean config show` | Exibe o perfil atual e os caminhos dos arquivos de configuração |
| `/eclean config validate` | Valida em modo somente leitura o perfil atual e os arquivos de idioma no disco; não migra, não cria arquivos nem ativa serviços |
| `/eclean config diff` | Compara a configuração em execução com a configuração candidata no disco e mostra as alterações com valores antigos e novos, sem recarregar |
| `/eclean config effective [nome-do-mundo]` | Exibe as regras em execução; ao informar um mundo, lista as substituições de ativação/desativação, distância e intervalo daquele mundo e suas origens |
| `/eclean reload` | Valida e aplica a configuração e os arquivos de idioma |

Na primeira atualização a partir de uma versão antiga, o EClean valida a configuração antiga, migra as regras de proteção, os mundos desativados e as chaves de funcionalidade existentes para o perfil `normal` e mantém permanentemente os arquivos originais em `config-backup-<carimbo-de-tempo>/`. Configurações legadas de funcionalidades ausentes não ativam a limpeza automaticamente; campos não reconhecidos precisam ser corrigidos primeiro.

## Exemplo completo de configuração normal

A seguir estão todos os campos compatíveis com o perfil `normal`, com os valores padrão. Você pode copiar o bloco inteiro e editá-lo conforme necessário; campos omitidos usam os padrões internos.

```yaml
global:
  language: zh_cn
  debug: false
  debugCooldownMillis: 1000

cleanup:
  intervalSeconds: 600
  cron: null
  cleanWhenNoPlayers: true
  broadcastWhenNoPlayers: true
  alertEnabled: false
  alertEntityThreshold: 500
  alertCheckIntervalSeconds: 600

drop:
  enabled: true
  disabledWorlds: []
  mode: keep-matching
  protectEnchanted: false
  protectLore: false
  protectWrittenBook: false
  matchers: []
  maxDistance: null
  typeRules: {}

living:
  enabled: true
  disabledWorlds: []
  mode: remove-matching
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
  protectTamed: true
  protectAllay: true
  matchers: []
  maxDistance: null
  typeRules: {}

chunkDensity:
  enabled: true
  disabledWorlds: []
  protectTamed: true
  protectAllay: true
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
  alertThreshold: 50
  entityLimits: {}

trashcan:
  enabled: true
  collectFromDropCleanup: true
  clearIntervalSeconds: 600
  stacking:
    enabled: true
    sortByCount: true
    showRemainingTimeInLore: true
  despawnRecovery:
    enabled: false
    disabledWorlds: []
    matchers: []

perWorld:
  worlds: {}

advanced:
  menu:
    primaryColor: "<gold>"
    secondaryColor: "<gray>"
    accentColor: "<yellow>"
  scheduler:
    cleanupTickIntervalTicks: 20
    trashcanTickIntervalTicks: 20
    chunkScanBatchSize: 100
    chunkScanIntervalTicks: 10
  papi:
    enabled: true
  bStats:
    enabled: true
  update:
    enabled: true
```

## Referência rápida de campos

### global

| Campo | Valor padrão | Descrição |
| --- | --- | --- |
| `language` | `zh_cn` | Idioma usado pelo console, por origens que não são jogadores e por jogadores sem tradução disponível; jogadores seguem o idioma do cliente por padrão |
| `debug` | `false` | Define se mensagens de depuração são emitidas; também pode ser alternado temporariamente com `/eclean debug` |
| `debugCooldownMillis` | `1000` | Janela de agrupamento de mensagens de depuração idênticas (milissegundos), deve ser ≥ 0 |
| `updateCheck` | `true` | Chave legada de verificação de atualizações, ainda compatível; em configurações novas, recomenda-se usar `advanced.update.enabled` |

### cleanup

| Campo | Valor padrão | Descrição |
| --- | --- | --- |
| `intervalSeconds` | `600` | Intervalo da limpeza automática (segundos), deve ser ≥ 1; ignorado quando `cron` está ativo |
| `cron` | `null` | Quartz Cron, por exemplo `0 0 3 * * ?`; `null` ou string vazia indica agendamento por intervalo |
| `cleanWhenNoPlayers` | `true` | Define se a limpeza automática continua normalmente quando não há jogadores online; `false` restringe apenas a limpeza automática, e administradores ainda podem executá-la manualmente |
| `broadcastWhenNoPlayers` | `true` | Define se o anúncio de limpeza é transmitido normalmente quando não há jogadores online |
| `alertEnabled` | `false` | Ativa os alertas de quantidade por mundo e por tipo de entidade |
| `alertEntityThreshold` | `500` | Gera alerta quando a quantidade atinge esse valor, deve ser ≥ 0; a contagem é feita por "mundo + tipo de entidade" e o alerta dispara ao atingir o valor |
| `alertCheckIntervalSeconds` | `600` | Intervalo de verificação dos alertas de quantidade (segundos), deve ser ≥ 1 |

### drop

| Campo | Valor padrão | Descrição |
| --- | --- | --- |
| `enabled` | `true` | Ativa a limpeza de itens no chão; com `false`, nem a limpeza automática nem a manual de itens no chão remove nada |
| `disabledWorlds` | `[]` | Mundos excluídos da limpeza de itens no chão; regex com correspondência integral |
| `mode` | `keep-matching` | `remove-matching` remove apenas os itens correspondentes; `keep-matching` mantém os correspondentes e remove os demais |
| `blacklistMode` | `false` | Campo legado; um `mode` explícito tem prioridade; não use em configurações novas |
| `protectEnchanted` | `false` | Protege itens encantados |
| `protectLore` | `false` | Protege itens com lore |
| `protectWrittenBook` | `false` | Protege livros escritos assinados e livros e penas com conteúdo; livros e penas em branco continuam sujeitos às demais regras |
| `matchers` | `[]` | Lista de regex para tipos de item, com correspondência integral |
| `maxDistance` | `null` | Remove apenas itens no chão que estejam além dessa distância (em metros) do jogador mais próximo; `null` significa sem limite |
| `typeRules` | `{}` | Substituições exatas por tipo de item; a chave é o nome exato do tipo e é possível definir `enabled` e `maxDistance` |

Exemplo de `typeRules`:

```yaml
drop:
  maxDistance: 8
  typeRules:
    DIAMOND:
      enabled: false
    DIRT:
      maxDistance: 4
```

`DIAMOND` não participa da limpeza de itens no chão; `DIRT` só é removido quando está a mais de 4 blocos do jogador mais próximo; os demais tipos usam o `maxDistance: 8` global. O `maxDistance` de `typeRules` tem prioridade sobre a distância global e a distância de `perWorld`.

### living

| Campo | Valor padrão | Descrição |
| --- | --- | --- |
| `enabled` | `true` | Ativa a limpeza de entidades vivas |
| `disabledWorlds` | `[]` | Mundos excluídos da limpeza de entidades vivas; regex com correspondência integral |
| `mode` | `remove-matching` | Igual a `drop.mode` |
| `blacklistMode` | `true` | Campo legado; um `mode` explícito tem prioridade |
| `settings.cleanNamed` | `false` | Define se entidades com nome personalizado são removidas |
| `settings.cleanLeashed` | `false` | Define se entidades presas com laço são removidas |
| `settings.cleanMounted` | `false` | Define se entidades montadas ou sendo montadas são removidas |
| `protectTamed` | `true` | Protege entidades domadas |
| `protectAllay` | `true` | Protege Allays |
| `matchers` | `[]` | Lista de regex para tipos de entidade, com correspondência integral |
| `maxDistance` | `null` | Remove apenas entidades vivas que estejam além dessa distância do jogador mais próximo; `null` significa sem limite |
| `typeRules` | `{}` | Substituições exatas por tipo de entidade; a chave é o nome exato do tipo e é possível definir `enabled` e `maxDistance` |

### chunkDensity

| Campo | Valor padrão | Descrição |
| --- | --- | --- |
| `enabled` | `true` | Ativa a limpeza de densidade de chunks |
| `disabledWorlds` | `[]` | Mundos excluídos da limpeza de densidade; regex com correspondência integral |
| `protectTamed` | `true` | Protege entidades domadas; é uma configuração própria do módulo de densidade e não é substituída por `living` |
| `protectAllay` | `true` | Protege Allays |
| `settings.cleanNamed` | `false` | Permite que as regras de densidade removam entidades com nome personalizado |
| `settings.cleanLeashed` | `false` | Permite remover entidades presas com laço |
| `settings.cleanMounted` | `false` | Permite remover entidades montadas ou sendo montadas |
| `alertThreshold` | `50` | Gera alerta quando a quantidade de um único tipo de entidade em um chunk excede estritamente esse valor; a contagem inclui entidades protegidas |
| `entityLimits` | `{}` | Define limites por chunk e por tipo de entidade; a chave é uma regex e o valor é um inteiro não negativo; quando vazio, nenhuma entidade é removida |

`chunkDensity` conta e remove apenas entidades vivas (sem jogadores nem itens no chão). As configurações de proteção filtram primeiro, e depois `entityLimits` é aplicado: vários tipos de entidade que correspondem à mesma regex compartilham esse limite; regras sobrepostas são executadas na ordem de configuração, e os objetos já removidos por regras anteriores não são contados novamente nas regras seguintes. A contagem de `alertThreshold` ocorre antes da filtragem de proteção, por isso entidades protegidas também entram na quantidade do alerta.

### trashcan

| Campo | Valor padrão | Descrição |
| --- | --- | --- |
| `enabled` | `true` | Ativa a lixeira compartilhada; quando desativada, a limpeza de itens no chão remove diretamente, sem recuperação |
| `collectFromDropCleanup` | `true` | Define se a limpeza de itens no chão envia os itens para a lixeira; exige `trashcan.enabled` também como `true` |
| `clearIntervalSeconds` | `600` | Tempo de vida de cada entrada agregada em segundos, deve ser ≥ 1; `null` indica que as entradas não expiram por tempo dentro deste processo |
| `stacking.enabled` | `true` | Define se itens idênticos são mesclados automaticamente em uma única entrada |
| `stacking.sortByCount` | `true` | Define se as entradas são ordenadas por quantidade em ordem decrescente |
| `stacking.showRemainingTimeInLore` | `true` | Define se o tempo de vida restante é exibido na descrição da entrada |
| `despawnRecovery.enabled` | `false` | Define se itens no chão que desaparecem naturalmente são recuperados; exige `trashcan.enabled` |
| `despawnRecovery.disabledWorlds` | `[]` | Mundos excluídos da recuperação de desaparecimento natural; regex com correspondência integral |
| `despawnRecovery.matchers` | `[]` | Regex de tipos de item a recuperar, com correspondência integral; quando vazio, nenhum item é recuperado |

A lixeira usa armazenamento em memória: conteúdo, prazos de expiração, histórico e contadores acumulados de remoção não são mantidos entre reinicializações do servidor. A mesclagem de novos itens não estende o prazo de expiração das entradas existentes.

### perWorld

| Campo | Valor padrão | Descrição |
| --- | --- | --- |
| `worlds.<mundo>.enabled` | Não definido | Quando definido como `false`, a limpeza de itens no chão, de entidades vivas e de densidade desse mundo não participa da limpeza automática nem manual, nem do agendamento automático |
| `worlds.<mundo>.intervalSeconds` | Não definido | Substitui o intervalo de limpeza automática desse mundo (segundos), deve ser ≥ 1; não pode ser usado junto com `cleanup.cron` |
| `worlds.<mundo>.dropMaxDistance` | Não definido | Substitui `drop.maxDistance` para esse mundo |
| `worlds.<mundo>.livingMaxDistance` | Não definido | Substitui `living.maxDistance` para esse mundo |

As chaves de `perWorld.worlds` são nomes exatos de mundo, não regex. No Paper / Folia / Purpur, use o nome da pasta do mundo, por exemplo `world`, `world_nether`; no Fabric / NeoForge, use o ID da dimensão, por exemplo `minecraft:overworld`, `minecraft:the_nether`. Chaves que contêm dois-pontos precisam de aspas no YAML.

### advanced

| Campo | Valor padrão | Descrição |
| --- | --- | --- |
| `menu.primaryColor` | `<gold>` | Cor do título do menu; deve ser uma única tag de cor MiniMessage |
| `menu.secondaryColor` | `<gray>` | Cor do texto descritivo |
| `menu.accentColor` | `<yellow>` | Cor das dicas de ação |
| `scheduler.cleanupTickIntervalTicks` | `20` | Intervalo de verificação do temporizador de limpeza (ticks), 1–1200; não altera os segundos reais de `intervalSeconds` |
| `scheduler.trashcanTickIntervalTicks` | `20` | Intervalo de verificação de expiração da lixeira (ticks), 1–1200; não altera o prazo real de expiração das entradas |
| `scheduler.chunkScanBatchSize` | `100` | Número máximo de chunks enviados por lote a cada varredura, 1–1000 |
| `scheduler.chunkScanIntervalTicks` | `10` | Ticks de espera entre a conclusão do lote anterior e o envio do próximo, 1–1200 |
| `papi.enabled` | `true` | Define se a extensão do PlaceholderAPI é registrada; apenas Paper / Folia / Purpur e com o PAPI instalado |
| `bStats.enabled` | `true` | Ativa o envio de estatísticas ao bStats |
| `update.enabled` | `true` | Define se atualizações são verificadas; o legado `global.updateCheck: false` também desativa a verificação |

## Modos e regras de correspondência

### Os dois modos de limpeza

| `mode` | `matchers` vazio | `matchers` não vazio |
| --- | --- | --- |
| `remove-matching` | Não limpa nenhum objeto | Limpa apenas os objetos correspondentes |
| `keep-matching` | Limpa todos os objetos desprotegidos | Mantém os objetos correspondentes e limpa os demais objetos não protegidos |

Aqui, "proteção" inclui as configurações de proteção do próprio módulo: `protectEnchanted`, `protectLore`, `protectWrittenBook`, `protectTamed`, `protectAllay`, `settings.*` e os tipos com `enabled: false` em `typeRules`.

### Como escrever regex

`matchers`, `disabledWorlds` e as chaves de `entityLimits` são regex Java com **correspondência integral**, não "contém". Formas comuns:

| Forma | O que corresponde de fato |
| --- | --- |
| `DIAMOND` | Apenas `DIAMOND`; não corresponde a `DIAMOND_BLOCK` nem a `DIAMOND_ORE` |
| `DIAMOND.*` | `DIAMOND`, `DIAMOND_BLOCK`, `DIAMOND_ORE` etc. |
| `ZOMBIE` | Apenas `ZOMBIE`; não corresponde a `ZOMBIE_VILLAGER` |
| `ZOMBIE.*` | `ZOMBIE`, `ZOMBIE_VILLAGER` etc. |
| `.*` | Todos |
| `EXAMPLE:.*` | Todos os tipos de mod cujo namespace é `EXAMPLE` |
| `world.*` | Nomes de mundo como `world`, `world_nether`, `world_the_end` |

- Nomes de tipos vanilla não têm namespace, por exemplo `DIAMOND`, `ZOMBIE`.
- Tipos de mod usam `namespace:caminho` em maiúsculas, por exemplo `EXAMPLE:CUSTOM_MOB`.
- As chaves de `typeRules` e `perWorld.worlds` são strings exatas, não regex.
- No YAML, recomenda-se colocar as chaves de regex entre aspas, principalmente quando contêm caracteres como `*`, `?` ou `[`, por exemplo `"ZOMBIE.*": 30`.

### Limites de distância

`drop.maxDistance` e `living.maxDistance` significam que apenas os objetos que estão **além** dessa distância do jogador mais próximo são removidos. `null` significa sem limite. Quando não há jogadores online, considera-se que a distância está "além", portanto os objetos são removidos. O `maxDistance` de `typeRules` tem prioridade sobre o valor global e sobre a substituição de `perWorld`.

## Cenários comuns

### Limpar apenas itens no chão de pedra e terra

```yaml
drop:
  enabled: true
  mode: remove-matching
  matchers: ["STONE", "DIRT"]
living:
  enabled: false
chunkDensity:
  enabled: false
```

`STONE` não corresponde a `STONE_SLAB`; para incluir as variantes, use `STONE.*`.

### Limpar apenas zumbis (incluindo aldeões zumbis etc.)

```yaml
drop:
  enabled: false
chunkDensity:
  enabled: false
living:
  enabled: true
  mode: remove-matching
  matchers: ["ZOMBIE.*"]
```

Se quiser remover apenas zumbis comuns, use `ZOMBIE`.

### Não limpar nada em um mundo

```yaml
perWorld:
  worlds:
    world_nether:
      enabled: false
```

Fabric / NeoForge:

```yaml
perWorld:
  worlds:
    "minecraft:the_nether":
      enabled: false
```

Também é possível excluir o mundo individualmente em `disabledWorlds` de cada módulo, por exemplo `drop.disabledWorlds: ["world_nether"]`; porém `perWorld.worlds.<mundo>.enabled: false` desativa ao mesmo tempo a limpeza de itens no chão, de entidades vivas e de densidade nesse mundo.

### Alterar o intervalo da limpeza automática

```yaml
cleanup:
  intervalSeconds: 1800
  cron: null
```

Se havia um `cron` definido, primeiro altere-o para `null`. Se algum mundo em `perWorld` tiver `intervalSeconds`, não é possível ativar `cleanup.cron` ao mesmo tempo.

### Limpar às 3h da manhã todos os dias

```yaml
cleanup:
  cron: "0 0 3 * * ?"
  intervalSeconds: 600
```

Com `cron` ativo, `intervalSeconds` deixa de determinar o horário da limpeza automática. `cron` usa o formato Quartz, não o formato de cinco campos do crontab do Linux. Não é possível definir `intervalSeconds` em `perWorld`; caso contrário, a validação falha.

### Proteger entidades com nome, domadas, presas com laço e montadas

```yaml
living:
  protectTamed: true
  protectAllay: true
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
chunkDensity:
  protectTamed: true
  protectAllay: true
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
```

`living` e `chunkDensity` têm cada um seu próprio conjunto de proteções, sem herança entre eles. Alterar apenas um dos módulos não afeta o outro.

### Limpar apenas itens no chão distantes dos jogadores

```yaml
drop:
  maxDistance: 8
```

Itens no chão que estão a até 8 blocos do jogador mais próximo não são removidos; apenas os que estão a mais de 8 blocos são removidos. Sem jogadores online, todos os itens no chão são tratados como "além".

### Desativar a verificação de atualizações e o bStats

```yaml
advanced:
  update:
    enabled: false
  bStats:
    enabled: false
```

O legado `global.updateCheck: false` ainda desativa a verificação de atualizações; em configurações novas, recomenda-se usar `advanced.update.enabled`.

### Não recuperar itens no chão removidos, apenas excluí-los

```yaml
trashcan:
  enabled: false
```

Ou mantenha a lixeira ativa, mas desative a recuperação de itens no chão:

```yaml
trashcan:
  enabled: true
  collectFromDropCleanup: false
```

Se qualquer um dos dois estiver desativado, a limpeza de itens no chão exclui diretamente, sem passar pela lixeira.

### Lixeira sem expiração por tempo

```yaml
trashcan:
  clearIntervalSeconds: null
```

Só não expira dentro do processo atual do servidor; após reiniciar, tudo ainda é perdido.

### Recuperar itens no chão que desaparecem naturalmente

```yaml
trashcan:
  enabled: true
  despawnRecovery:
    enabled: true
    disabledWorlds: []
    matchers: ["DIAMOND", "DIAMOND.*"]
```

Recupera apenas os tipos de item correspondentes; com `matchers` vazio, nenhum item é recuperado. Trata apenas o desaparecimento natural, não itens recolhidos por jogadores nem removidos pela limpeza.

### Ativar alertas de quantidade de entidades

```yaml
cleanup:
  alertEnabled: true
  alertEntityThreshold: 500
  alertCheckIntervalSeconds: 600
```

A contagem é feita por mundo e por tipo de entidade; ao atingir o limite, os jogadores online com a permissão `eclean.alerts` recebem um aviso. Isso não é o mesmo que `chunkDensity.alertThreshold`: esse último conta um único tipo de entidade por chunk e só aparece no resultado da limpeza de densidade.

### Desativar temporariamente toda a limpeza

```yaml
drop:
  enabled: false
living:
  enabled: false
chunkDensity:
  enabled: false
```

Desativar um módulo também faz com que o comando manual `/eclean clean ...` deixe de remover objetos desse módulo. Atualmente não existe uma chave separada para "desativar apenas a limpeza automática"; se precisar manter a limpeza manual, não desative os módulos e lembre-se de que a limpeza automática continuará rodando por intervalo ou Cron.

## Como verificar depois de alterar e o que fazer se algo quebrar

Ordem recomendada:

1. `/eclean config validate`: verifica apenas o perfil atual e os arquivos de idioma no disco, sem aplicar alterações.
2. `/eclean config diff`: mostra quais campos diferem da configuração em execução, sem recarregar.
3. `/eclean reload`: valida e aplica a configuração e os arquivos de idioma; em caso de falha, continua usando a última configuração válida.
4. `/eclean config effective [nome-do-mundo]`: confirma as regras em execução, as substituições por mundo e suas origens.
5. `/eclean clean --preview`: pré-visualiza os objetos que seriam removidos, sem remover, sem gravar histórico e sem alterar a contagem regressiva.

Se a primeira inicialização falhar ao carregar, a limpeza automática e manual e a recuperação são pausadas; corrija os arquivos e execute `/eclean reload` para retomar. A exclusão acidental de um arquivo de configuração existente também gera erro e não recria as regras padrão, que poderiam ampliar o escopo de remoção.

Antes de alterar regras de grande alcance, recomenda-se copiar o diretório de dados ou, no mínimo, o diretório `config/`. O diretório `config-backup-<carimbo-de-tempo>/` gerado pela atualização de uma versão antiga é mantido permanentemente; não continue editando-o como se fosse a configuração em execução.

## Idioma e interface

- Os servidores backend exibem respostas de comando, menus, anúncios de limpeza e alertas no idioma do cliente Minecraft de cada jogador, sem exigir mod no cliente. Após trocar o idioma, feche e abra novamente os menus já abertos.
- O console, origens de comando que não são jogadores e jogadores sem tradução disponível usam `global.language`, cujo padrão é `zh_cn`.
- Idiomas internos: `zh_cn`, `zh_tw`, `en_us`, `ja_jp`, `ko_kr`, `de_de`, `fr_fr`, `es_es`, `pt_br`, `ru_ru`. Outras regiões do mesmo idioma usam a tradução correspondente, por exemplo `zh_hk` usa chinês tradicional, `es_mx` usa espanhol e `en_gb` usa inglês.
- É possível substituir parte dos textos ou adicionar novos idiomas em `lang/<código-de-idioma>.yml` no diretório de dados, por exemplo `lang/fr_ca.yml`. Mantenha os placeholders como `{world}` e as tags MiniMessage; após salvar, execute `/eclean reload`. Entradas ausentes ou incompatíveis usam como fallback o idioma interno ou o do servidor; arquivos de idioma adicionais com formato inválido geram um aviso e são ignorados, e os arquivos de tradução existentes não são substituídos.
- Nomes de entidades e itens usam a tradução do Minecraft; IDs do jogo e chaves de configuração não são traduzidos. A busca da lixeira aceita nomes vanilla no idioma do cliente, nomes em inglês e IDs de item; nomes personalizados de pacotes de recursos ou mods do cliente não fazem parte do índice de busca vanilla.
- As cores do menu são controladas pelas três tags de cor de `advanced.menu` e não alteram os metadados dos itens em si.

## Agendamento, varredura e outros comportamentos

- A limpeza e as estatísticas varrem os chunks em lotes; por padrão, até 100 chunks por lote, com espera de 10 ticks após a conclusão do lote anterior antes de enviar o próximo. A limpeza ignora chunks descarregados e os contabiliza no resultado; se as estatísticas encontrarem um chunk descarregado ou uma falha de tarefa, reportam falha de coleta e mantêm o último cache completo.
- Quando módulos de limpeza estão ativos e `cleanup.cleanWhenNoPlayers: true` está definido, o Fabric e o NeoForge mantêm o servidor vazio em execução para realizar a limpeza agendada; caso contrário, seguem a configuração de pausa `pause-when-empty-seconds`. Limpezas manuais inacabadas são concluídas primeiro.
- A verificação de atualizações é executada pela primeira vez cerca de 20 segundos após a inicialização ou a ativação e, depois, a cada 6 horas. As versões são comparadas por SemVer, com prefixo `v` permitido; instalações estáveis só são avisadas sobre versões estáveis mais novas, e instalações pré-lançamento podem ser avisadas sobre versões pré-lançamento mais novas. Falhas na verificação geram avisos limitados por intervalo e não baixam nem instalam atualizações automaticamente.

## Próximos passos

- Comandos, argumentos e operações de menu: [Comandos e menus](Commands.md)
- Nós de permissão e exemplos de autorização: [Permissões](Permissions.md)
- Exibir estatísticas no TAB e em placares: [Placeholders do PlaceholderAPI](Placeholders.md)
- Regras unificadas para vários servidores backend: [Configuração centralizada do Velocity](Velocity.md)
