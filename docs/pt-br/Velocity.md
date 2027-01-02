# Configuração centralizada do Velocity

[Voltar ao início](index.md) · [Configuração](Configuration.md)

O plugin do Velocity apenas valida, publica e distribui configurações. **A limpeza continua sendo executada por cada servidor backend**; o proxy não varre entidades nem executa comandos remotamente. Use o Velocity 4.4.2 e o Java 25. Este recurso está atualmente em Beta; recomenda-se primeiro testar em um ou dois servidores backend não críticos de uma whitelist.

## Quando consultar esta página

- Se você tem apenas um servidor backend ou se cada servidor backend gerencia suas próprias regras: não é necessário usar a configuração centralizada; configure localmente em cada servidor backend conforme a [Configuração](Configuration.md).
- Se vários servidores backend precisam de regras unificadas, de testes primeiro em parte deles e de rollback unificado em caso de problemas: continue a leitura.

Mesmo com a configuração centralizada ativada, a limpeza continua acontecendo nos servidores backend; quando o proxy fica offline, os servidores backend continuam usando a última regra gerenciada aplicada, até que você devolva explicitamente o gerenciamento local.

## Conceitos básicos

| Termo | Significado |
| --- | --- |
| Rascunho | Configuração em `config-sync/draft/` no proxy; salvar o rascunho não publica automaticamente |
| Pré-visualização | Valida o rascunho, lista os servidores backend de destino, exclusões e alterações e retorna um código de confirmação; não aplica nada |
| Publicação | Publica as regras pré-visualizadas como uma nova versão usando o código de confirmação |
| Versão | Número de versão incrementado a cada publicação; os servidores backend buscam por versão |
| Implantação gradual / piloto | Envia primeiro as novas regras para parte dos servidores backend como teste e, após confirmação, as promove para os demais |
| Snapshot gerenciado | Última regra do proxy aplicada com sucesso por um servidor backend; continua utilizável quando o proxy fica offline ou reinicia |
| Devolver ao gerenciamento local | Fazer o servidor backend parar de usar o snapshot gerenciado e voltar a usar sua própria configuração local |

## Instalação e diretórios

1. Coloque o Universal JAR do EClean em `plugins/` do Velocity; os diretórios `plugins/` dos servidores backend Paper, Folia e Purpur também usam o mesmo JAR. Servidores backend Fabric e NeoForge instalam o JAR de mod da mesma distribuição compatível com o loader e a versão do jogo. Remova o JAR antigo do EClean antes de reiniciar.
2. Após iniciar o Velocity, um template de `plugins/eclean/config-sync/` é gerado. A estrutura do diretório é aproximadamente:

```text
plugins/eclean/config-sync/
├── settings.yml          # Escuta do proxy e registro de servidores backend
├── draft/
│   ├── default.yml       # Regras base para toda a rede
│   ├── scope.yml         # Para quais servidores backend enviar
│   ├── groups/           # Opcional: substituições por grupo
│   └── servers/          # Opcional: substituições por servidor
└── state.json            # Gerado após a execução: histórico de publicações e status
```

3. Cada servidor backend que precisa de sincronização usa um **token aleatório diferente** (pelo menos 32 caracteres seguros para URL), injetado no Velocity e no servidor backend correspondente por variável de ambiente do processo. Não escreva o valor do token em configurações, comandos, logs ou repositórios de versão.

Duas formas de gerar o token:

```bash
# Linux / macOS
openssl rand -hex 32
```

```powershell
# PowerShell 7 / .NET
[Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)).ToLowerInvariant()
```

### Definir variáveis de ambiente

O processo do proxy precisa enxergar todas as variáveis de token dos servidores backend listados em `settings.yml`; cada processo de servidor backend precisa enxergar a variável especificada por `token-env` em seu próprio `sync.yml`. Os nomes das variáveis podem ser definidos livremente, mas devem seguir `[A-Za-z_][A-Za-z0-9_]{0,127}`; o que se escreve no arquivo de configuração é o nome da variável, não o valor do token.

Exemplo no Linux (systemd):

```text
# /etc/eclean-sync.env, permissões definidas como 600
ECLEAN_SYNC_SURVIVAL_TOKEN=<sequência aleatória longa gerada>
ECLEAN_SYNC_LOBBY_TOKEN=<outra sequência aleatória longa diferente>
```

```ini
# Na unidade de serviço systemd
EnvironmentFile=/etc/eclean-sync.env
```

Exemplo no Windows:

```powershell
setx ECLEAN_SYNC_SURVIVAL_TOKEN "<sequência aleatória longa gerada>"
```

`setx` afeta apenas processos iniciados depois; após configurar, reabra o terminal e reinicie o Velocity e os servidores backend. Em painéis de hospedagem, adicione variáveis com o mesmo nome na área de variáveis de ambiente das configurações de inicialização e reinicie o processo.

## Fluxo mínimo de integração: conectar primeiro um servidor backend

O exemplo abaixo usa o servidor backend `survival` e a variável de token `ECLEAN_SYNC_SURVIVAL_TOKEN`.

### 1. Configurar a escuta do proxy

Edite o `plugins/eclean/config-sync/settings.yml` do Velocity:

```yaml
enabled: true
bind: 127.0.0.1
port: 8798
backends:
  survival: ECLEAN_SYNC_SURVIVAL_TOKEN
```

- As chaves de `backends` devem coincidir exatamente com os nomes de servidores backend registrados no Velocity. O nome do servidor backend só pode conter letras minúsculas, números, pontos, sublinhados ou hífens, e deve começar com uma letra ou número.
- Um servidor backend só pode usar seu próprio token; servidores backend diferentes não podem compartilhar o mesmo token.
- Por padrão, `enabled: false` e nada é escutado. `bind: 127.0.0.1` aceita apenas conexões loopback locais; para conexões entre máquinas, consulte "Entre máquinas e HTTPS" abaixo.

### 2. Configurar a sincronização do servidor backend

No diretório de dados do EClean de cada servidor backend que precisa de sincronização (Paper / Folia / Purpur: `plugins/EClean-Modern/`; Fabric / NeoForge: `config/eclean/`), crie o `sync.yml`:

```yaml
enabled: true
endpoint: http://127.0.0.1:8798
server-id: survival
token-env: ECLEAN_SYNC_SURVIVAL_TOKEN
poll-seconds: 30
use-local-on-start: false
```

- `server-id` deve coincidir com a chave em `backends` do proxy.
- `token-env` é o nome da variável de ambiente no processo desse servidor backend.
- `endpoint` contém apenas o protocolo, o host e a porta opcional; o caminho só pode ser vazio ou `/`, sem parâmetros, fragmentos ou informações de usuário. HTTP só é permitido para `localhost`, `127.0.0.1` ou `[::1]`.
- `poll-seconds` pode ser definido entre 5 e 3600 segundos.
- `use-local-on-start: true` não pode ser usado junto com `enabled: true`.

### 3. Escrever o rascunho e escolher o escopo

O `config-sync/draft/default.yml` do proxy contém as regras base para toda a rede e deve definir explicitamente estas quatro chaves; no template, todas são `false`:

```yaml
drop:
  enabled: true
  mode: remove-matching
  matchers: ["STONE"]
living:
  enabled: false
chunkDensity:
  enabled: false
trashcan:
  enabled: true
```

O exemplo acima remove apenas itens no chão de pedra e mantém a lixeira. Você pode escrever regras mais completas com os campos da [Configuração](Configuration.md).

Só é permitido sincronizar estas partes: `cleanup`, `drop`, `living`, `chunkDensity`, `trashcan` e `perWorld`. Idioma, permissões, capacidade de agendamento, verificação de atualizações e credenciais de conexão continuam sendo gerenciados localmente por cada servidor backend.

O `config-sync/draft/scope.yml` define para quem enviar:

```yaml
mode: allowlist
servers: [survival]
```

- `allowlist` é o modo padrão do template; uma lista vazia significa não enviar para ninguém.
- `denylist` envia para os servidores backend registrados para sincronização que não foram excluídos.
- Servidores backend não registrados para sincronização nunca recebem.
- Aqui se usa o nome do servidor backend no Velocity, não o nome do mundo, e não há suporte a curingas.

### 4. Pré-visualizar, publicar e confirmar

Execute no **console do Velocity**:

```text
/eclnetwork config preview
/eclnetwork config publish <código de confirmação>
/eclnetwork config status
```

- Salvar o rascunho não publica automaticamente.
- `preview` valida o rascunho, lista os destinos, os servidores excluídos e as alterações de cada servidor e retorna um código de confirmação; não aplica nada.
- `publish` publica as regras pré-visualizadas. Após alterar o rascunho, é necessário pré-visualizar novamente; o código de confirmação tem validade curta.
- `status` exibe a versão de destino, a consulta mais recente, a versão realmente aplicada e os códigos de motivo de rejeição dos servidores backend. Ausência de resposta não significa que foi aplicado.
- A execução dentro do jogo exige a permissão `eclean.network.config` no proxy; o console do proxy está sempre disponível.

Somente quando `status` mostrar que o servidor backend aplicou a versão de destino a integração é considerada bem-sucedida. Se aparecer rejeição, consulte primeiro o código de motivo e depois verifique o token, o nome do servidor backend, o escopo e o conteúdo da configuração.

## Rascunhos, substituições e mesclagem

Arquivos em `draft/`:

- `default.yml`: regras base para toda a rede.
- `scope.yml`: seleciona os servidores backend de destino e os grupos.
- `groups/<ID-do-grupo>.yml`: opcional, substituições por grupo.
- `servers/<nome-do-servidor>.yml`: opcional, substituições por servidor.

A ordem de aplicação é: primeiro `default.yml`, depois os grupos correspondentes na ordem listada em `scope.yml` (os posteriores têm prioridade) e, por fim, as substituições por servidor. Mapas são mesclados chave por chave; listas e escalares são substituídos por inteiro. É possível usar `{}` para esvaziar um mapa aninhado e `[]` para esvaziar uma lista. Para regras sensíveis à ordem, recomenda-se primeiro esvaziar na substituição e depois reescrever na ordem desejada.

Exemplo:

```yaml
# scope.yml
mode: allowlist
servers: [survival, lobby]
groups:
  - id: gameplay
    servers: [survival]
```

```yaml
# groups/gameplay.yml
drop:
  matchers: ["STONE", "DIRT"]
```

```yaml
# servers/survival.yml
cleanup:
  intervalSeconds: 1200
```

O `matchers` do grupo `gameplay` **substitui por inteiro** o `matchers` padrão, sem acrescentar; o `intervalSeconds` de `survival` substitui apenas o desse servidor backend.

## Publicação normal, rollback e histórico

| Comando | Comportamento |
| --- | --- |
| `/eclnetwork config preview` | Valida o rascunho, lista os destinos, os servidores excluídos e as alterações de cada servidor e retorna um código de confirmação; não aplica nada |
| `/eclnetwork config publish <código de confirmação>` | Publica as regras pré-visualizadas |
| `/eclnetwork config status` | Exibe a versão de destino, a consulta mais recente, a versão realmente aplicada e o motivo de rejeição |
| `/eclnetwork config history [versão]` | Exibe as versões publicadas salvas ou abre os detalhes de auditoria de uma versão especificada |
| `/eclnetwork config rollback <versão>` | Pré-visualiza o rollback |
| `/eclnetwork config rollback <versão> <código de confirmação>` | Publica este rollback com uma versão mais alta |

O rollback de uma versão normal restaura apenas as regras dos servidores backend que **têm sincronização permitida atualmente e também estavam incluídos na versão antiga**; não reinclui servidores excluídos nem altera os destinos atuais que não constam da versão antiga. O rollback gera uma versão mais alta, que também pode ser buscada por servidores backend afetados que estavam temporariamente offline. O rollback **não restaura entidades ou itens já removidos**.

Antes de atualizar o plugin do Velocity, faça backup de `plugins/eclean/config-sync/state.json`. A versão nova consegue ler os arquivos Beta existentes e não redefine a identidade do publicador; plugins antigos não conseguem ler arquivos gerados pela versão nova. Não substitua diretamente o arquivo novo por um backup antigo, pois os servidores backend não aceitam uma versão mais baixa.

## Implantação gradual

Quando dois ou mais servidores backend gerenciados precisam alterar regras, é possível testar primeiro em parte deles.

- Na primeira integração, use primeiro um `publish` normal para estabelecer a linha de base.
- A implantação gradual não altera o escopo de servidores backend já publicado; os pilotos só podem ser escolhidos entre os servidores backend que realmente têm alterações, e pelo menos um servidor deve ficar para a promoção.
- Para adicionar ou remover servidores backend gerenciados, execute uma publicação normal separadamente.
- Editar o rascunho após o início da implantação gradual não altera as regras já congeladas.

| Comando | Comportamento |
| --- | --- |
| `/eclnetwork config rollout preview <servidor1,servidor2>` | Pré-visualiza as diferenças de regras, os servidores piloto e os servidores que não receberão a atualização por enquanto |
| `/eclnetwork config rollout start <servidor1,servidor2> <código de confirmação>` | Congela as regras revisadas e envia apenas aos pilotos; as regras e a versão de destino dos demais servidores não mudam |
| `/eclnetwork config rollout status` | Exibe a fase de implantação gradual e o status de aplicado, rejeitado e sem resposta dos pilotos |
| `/eclnetwork config rollout promote [código de confirmação]` | Sem código de confirmação, apenas pré-visualiza; a promoção só é possível depois que todos os pilotos confirmarem a aplicação da configuração da mesma fase |
| `/eclnetwork config rollout rollback [código de confirmação]` | Sem código de confirmação, apenas pré-visualiza; antes da promoção, restaura apenas os servidores piloto; depois da promoção, restaura apenas os servidores afetados por esta operação |

Exemplo de linha do tempo completa:

1. Use um `publish` normal para estabelecer a linha de base e confirme que todos os servidores backend gerenciados aplicaram.
2. Altere o rascunho, execute `rollout preview survival-1,survival-2` e depois `rollout start survival-1,survival-2 <código de confirmação>`.
3. Use `rollout status` ou `config status` para aguardar os servidores piloto reportarem que aplicaram.
4. Se os pilotos não apresentarem problemas: execute `rollout promote` para pré-visualizar e depois `rollout promote <código de confirmação>` para promover aos demais servidores.
5. Se os pilotos apresentarem problemas: execute `rollout rollback` para pré-visualizar e depois `rollout rollback <código de confirmação>`. O rollback não restaura entidades ou itens já removidos.

Não é possível promover se algum piloto rejeitar a versão desta fase ou não reportar, e o proxy não amplia o escopo automaticamente. Reiniciar o proxy preserva o plano, mas os pilotos precisam reportar novamente. Somente após concluir ou cancelar a fase de implantação gradual é possível executar uma publicação normal; após uma publicação mais recente, o rollback parcial da implantação gradual anterior não pode mais ser usado. Use `config history <versão>` para ver o operador, os destinos e os campos alterados de uma fase.

## Desconexão, exclusão e devolução ao gerenciamento local

- Um servidor backend só reporta aplicado após validar com sucesso e salvar o snapshot. Falhas de validação, gravação ou ativação mantêm a última regra válida.
- Quando o proxy fica offline, quando o servidor backend é removido da lista ou quando `enabled: false` é definido no `sync.yml` do servidor backend, **apenas as atualizações futuras são interrompidas**; não há retorno à configuração local, e o snapshot válido continua utilizável após reiniciar.
- Antes da primeira sincronização, o servidor backend continua usando sua configuração local válida.
- Os relatos de status são coletados gradualmente novamente após o proxy reiniciar; as publicações e o histórico ficam salvos no diretório de dados do proxy. Não limpe manualmente o estado de publicação para "fazer rollback".

Para devolver explicitamente ao gerenciamento local:

1. Verifique primeiro a configuração local do servidor backend e confirme que as regras estão corretas.
2. No `sync.yml` do servidor backend, defina ao mesmo tempo:

   ```yaml
   enabled: false
   use-local-on-start: true
   ```

3. Reinicie o servidor backend. O snapshot gerenciado só é removido depois que a configuração local passa na validação e é ativada.

O snapshot gerenciado é vinculado simultaneamente ao endereço do proxy, ao ID do servidor backend e à identidade persistente no histórico de publicações do proxy. Mesmo que um proxy seja montado novamente no endereço original, um novo publicador não consegue sobrescrever o snapshot antigo. Ao migrar, faça backup e preserve o histórico de publicações do proxy; se realmente precisar trocar a origem, primeiro devolva ao gerenciamento local conforme o fluxo acima e depois ative a sincronização.

Durante o período gerenciado, o servidor backend pode recarregar o idioma local e outros campos locais, mas não substitui as regras enviadas pelo proxy.

## Entre máquinas e HTTPS

Por padrão, apenas `127.0.0.1` é escutado. Para conexões entre máquinas:

- Restrinja o endereço de escuta a uma rede dedicada aos servidores backend e permita no firewall apenas os servidores backend;
- Configure TLS no proxy:

```yaml
tls:
  key-store: sync.p12
  password-env: ECLEAN_SYNC_TLS_PASSWORD
```

- `key-store` é um arquivo PKCS#12, com caminho relativo ao diretório `config-sync/`; `password-env` é o nome da variável de ambiente que guarda a senha do keystore.
- O nome do host no certificado deve corresponder ao domínio HTTPS usado pelo servidor backend, e a cadeia de certificados deve ser confiável para a JVM do servidor backend; não desative a verificação de certificados.
- Altere o `endpoint` do servidor backend para `https://seu-dominio:8798`.
- É possível gerar um certificado PKCS#12 com `keytool`, definindo `CN` e `SAN` como o domínio acessado pelos servidores backend.

Quando o proxy escuta em um endereço que não é loopback, o TLS é obrigatório; no lado do servidor backend, o HTTP também só é permitido para endereços loopback, então use HTTPS entre máquinas.

## Solução de problemas

**O servidor backend não busca a configuração**

Verifique: se `enabled` no `settings.yml` do proxy é `true` e se `bind`/`port` estão acessíveis; se as chaves de `backends` coincidem com os nomes de servidores backend registrados no Velocity; se o proxy e o servidor backend conseguem enxergar as variáveis de ambiente correspondentes; se cada token é diferente; se `server-id`, `token-env` e `endpoint` no `sync.yml` do servidor backend estão corretos; se o `allowlist` do `scope.yml` inclui esse servidor backend; se `enabled` no `sync.yml` do servidor backend é `true`.

**`status` mostra rejeição ou nenhuma resposta**

`status` exibe o código de motivo da rejeição. Ausência de resposta não significa que foi aplicado; após reiniciar o proxy, os relatos de status são coletados gradualmente. Primeiro corrija conforme o código de motivo e depois pré-visualize e publique novamente.

**`preview` falha**

Verifique a sintaxe YAML, se o `default.yml` define explicitamente as quatro chaves `enabled`, se há campos que não podem ser sincronizados, se o modo e os nomes de servidores backend do `scope.yml` são válidos e se o token e o `endpoint` atendem aos requisitos. As mensagens de erro indicam o problema específico.

**`publish` informa que o código de confirmação é inválido**

O código de confirmação tem validade curta, e o rascunho precisa ser pré-visualizado novamente se mudar após a pré-visualização. Execute `preview` novamente e publique com o novo código de confirmação.

**Após o proxy ficar offline, o servidor backend ainda mantém as regras antigas**

Esse é o comportamento esperado: o snapshot gerenciado continua em vigor. Para voltar à configuração local, defina `enabled: false` e `use-local-on-start: true` conforme a seção "devolver ao gerenciamento local" e reinicie.

**Após o rollback, as entidades não voltaram**

O rollback restaura apenas as regras e não restaura entidades ou itens já removidos.

**Após atualizar, não é possível ler o estado antigo**

Faça backup de `state.json` antes de atualizar; plugins antigos não conseguem ler arquivos gerados pela versão nova, então não substitua diretamente o arquivo novo por um backup antigo.

## Permissões de comando e idioma

- Os comandos de configuração do proxy são `/eclnetwork ...`. O console do proxy está sempre disponível; a execução dentro do jogo exige a permissão `eclean.network.config` no proxy. Permissões de servidores backend não concedem permissões no proxy.
- Os comandos de gerenciamento do proxy aceitam chinês simplificado e inglês; para jogadores, o idioma é escolhido pelo idioma do cliente, e para o console, pelo idioma da JVM do proxy; se não houver correspondência, usa-se inglês. O suporte multilíngue existente nos servidores backend não é afetado.

## Próximos passos

- Campos de configuração local e exemplo completo: [Configuração](Configuration.md)
- Comandos e menus: [Comandos e menus](Commands.md)
- Nós de permissão: [Permissões](Permissions.md)
