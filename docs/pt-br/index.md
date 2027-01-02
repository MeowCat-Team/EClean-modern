---
layout: docs-home
pageClass: docs-home-page
sidebar: false
intro:
  name: EClean Modern
  tagline: Configure a limpeza agendada, as regras de proteção e uma lixeira compartilhada no seu servidor de Minecraft.
  index: Documentação
  preview: Prévia da limpeza
  previewDetails: Confira o que as regras atuais limpariam sem remover nenhuma entidade.
  copy: Copiar comando
  copied: Comando copiado.
  copyError: Não foi possível acessar a área de transferência. Copie o comando manualmente.
resources:
  - title: Configuração
    details: Campos, valores padrão, exemplo completo de configuração e cenários comuns.
    link: /pt-br/Configuration
  - title: Comandos e menus
    details: Pré-visualização, limpeza, lixeira, menus e histórico de limpezas.
    link: /pt-br/Commands
  - title: Permissões
    details: Nós de permissão, modelos de cargo do LuckPerms e diferenças entre plataformas.
    link: /pt-br/Permissions
  - title: Placeholders
    details: Variáveis de estatística disponíveis para TAB, placares e hologramas.
    link: /pt-br/Placeholders
  - title: Configuração centralizada do Velocity
    details: Integração de servidores individuais, implantação gradual, rollback e devolução ao gerenciamento local.
    link: /pt-br/Velocity
  - title: GitHub
    details: Código-fonte, releases e relatos de problemas.
    link: https://github.com/MeowCat-Team/EClean-modern
---

## Primeiros passos em 5 minutos

<QuickPreview />

1. Instale o plugin ou mod (todas as plataformas exigem Java 25) e inicie o servidor uma vez para que o EClean gere os arquivos de configuração.
   - Paper / Folia / Purpur: `plugins/EClean-Modern/config/normal/config.yml`
   - Fabric / NeoForge: `config/eclean/config/normal/config.yml`
2. Antes de alterar as regras, execute `/eclean clean --preview` para confirmar o que a configuração padrão remove.
3. Quando precisar ajustar, edite `normal/config.yml` e execute, nesta ordem, `/eclean config validate` e `/eclean reload`.
4. Execute `/eclean clean --preview` novamente para confirmar o escopo da limpeza; só depois deixe a limpeza automática rodar.

> **Atenção:** A configuração padrão remove itens no chão periodicamente. A lixeira vem habilitada por padrão: os itens entram primeiro na lixeira e são mantidos por 600 segundos; o conteúdo da lixeira não é preservado após reiniciar o servidor. Para a explicação completa, consulte [Configuração](Configuration.md).

## Comandos comuns

| Comando | O que faz | Quando usar |
| --- | --- | --- |
| `/eclean clean --preview` | Pré-visualiza o escopo da limpeza sem remover entidades | Depois de alterar as regras, antes de ir ao ar |
| `/eclean clean` | Executa uma limpeza imediatamente | Depois de confirmar as regras |
| `/eclean reload` | Recarrega a configuração e o idioma | Depois de alterar a configuração |
| `/eclean trash` | Abre a lixeira compartilhada | Quando um jogador precisa recuperar itens |
| `/eclean history` | Exibe o histórico recente de limpezas | Ao investigar o resultado de uma limpeza |
| `/eclean config effective` | Exibe as regras em vigor e sua origem | Quando uma regra não funciona como esperado |

Para a lista completa de comandos, argumentos e operações de menu, consulte [Comandos e menus](Commands.md).
