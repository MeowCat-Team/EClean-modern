# Права

[На главную](index.md) · [Команды и меню](Commands.md)

EClean регистрирует отдельное право для каждой команды и операции; по умолчанию все они доступны только OP. `eclean.admin` — устаревшее общее право администратора, предоставляющее все возможности; `eclean.trash` эквивалентно праву на открытие корзины.

## Два момента, на которых легко ошибиться

**1. Нельзя выдать только «предпросмотр» без «выполнения»**

Для `--preview` нужны два права: право на соответствующую цель очистки и `eclean.command.clean.preview`. Однако то же право цели разрешает и реальную очистку. Например, если выданы и `eclean.command.clean.all`, и `eclean.command.clean.preview`, игрок может как предпросматривать, так и напрямую запускать `/eclean clean`.

Если не нужно, чтобы игрок выполнял очистку, не выдавайте ему право на цель очистки; тогда он не сможет использовать и `--preview`.

**2. Родительское право не обязательно включает все дочерние**

| Родительское право | Предоставляет | Не предоставляет |
| --- | --- | --- |
| `eclean.command.clean` | `clean.all`, `clean.entity`, `clean.drop`, `clean.chunk` | `clean.preview`, `clean.trash` |
| `eclean.command.stats` | `stats.self`, `stats.world`, `stats.gui` | — |
| `eclean.command.status` | `status.world`, `status.all` | — |
| `eclean.command.entity` | `entity.self`, `entity.world`, `entity.chunk` | — |
| `eclean.command.top` | `top.entity`, `top.chunk` | — |
| `eclean.command.trash` | `trash.open`, `trash.stats` | — |
| `eclean.command.show` | Открывает меню плотных сущностей | `show.teleport`, `show.clean` |

Для `stats gui <название мира>` при просмотре другого мира одновременно нужны `stats.gui` и `stats.world`.

## Выдача прав не-OP (пример для LuckPerms)

Команды ниже приведены для LuckPerms; другие плагины прав используют те же узлы, отличаются только команды. Замените имя группы на своё.

### Группа только для чтения

Может просматривать статистику, состояние, рейтинги, распределение сущностей, историю очистки и меню плотных сущностей, но не выполняет очистку, не телепортирует и не удаляет:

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

`show` разрешает только открыть меню плотных сущностей; для телепортации и удаления в меню дополнительно нужны `show.teleport` и `show.clean`, которые здесь не выданы.

### Группа дежурных модераторов

Может предпросматривать и выполнять очистку, просматривать историю и статистику:

```text
/lp group moderator permission set eclean.command.clean.all true
/lp group moderator permission set eclean.command.clean.preview true
/lp group moderator permission set eclean.command.history true
/lp group moderator permission set eclean.command.stats.self true
/lp group moderator permission set eclean.command.stats.world true
/lp group moderator permission set eclean.command.stats.gui true
```

Примечание: эта группа может реально выполнять `/eclean clean`, а не только предпросмотр. Если нужно разрешить только один вид очистки, замените `clean.all` на `clean.drop`, `clean.entity` или `clean.chunk`.

### Группа помощников по корзине

```text
/lp group helper permission set eclean.command.trash.open true
/lp group helper permission set eclean.command.trash.stats true
/lp group helper permission set eclean.alerts true
```

Если нужно разрешить очистку корзины, дополнительно выдайте `eclean.command.clean.trash`.

### Группа администраторов

```text
/lp group admin permission set eclean.admin true
```

Либо используйте OP. `eclean.admin` предоставляет все возможности EClean.

После выдачи прав предложите игроку ввести `/eclean`: в автодополнении отобразятся только доступные ему команды. Также можно проверить действие узлов командой проверки из плагина прав.

## Сводная таблица узлов прав

### Очистка

| Узел права | Разрешённое действие |
| --- | --- |
| `eclean.command.clean` | Родительское право: разрешает выполнение `all`, `entity`, `drop`, `chunk`; не включает `preview` и `clean.trash` |
| `eclean.command.clean.all` | Выполнение полной очистки, включая `/eclean clean` и `/eclean clean all ...` |
| `eclean.command.clean.entity` | Выполнение очистки существ |
| `eclean.command.clean.drop` | Выполнение очистки выпавших предметов |
| `eclean.command.clean.chunk` | Выполнение очистки плотных сущностей |
| `eclean.command.clean.preview` | Использование `--preview`; дополнительно требуется право на соответствующую цель очистки |
| `eclean.command.clean.trash` | Очистка общей корзины |

### Настройка и обслуживание

| Узел права | Разрешённое действие |
| --- | --- |
| `eclean.command.config` | Просмотр, проверка и сравнение конфигурации, переключение профилей |
| `eclean.command.reload` | Перезагрузка конфигурации и языковых файлов |
| `eclean.command.debug` | Переключение отладочных сообщений |

### Статистика и запросы

| Узел права | Разрешённое действие |
| --- | --- |
| `eclean.command.stats` | Родительское право: предоставляет `stats.self`, `stats.world`, `stats.gui` |
| `eclean.command.stats.self` | Просмотр статистики текущего мира |
| `eclean.command.stats.world` | Просмотр статистики указанного мира; также требуется для `stats gui <мир>` при просмотре другого мира |
| `eclean.command.stats.gui` | Открытие меню статистики |
| `eclean.command.status.world` | Просмотр состояния указанного мира |
| `eclean.command.status.all` | Просмотр состояния всего сервера |
| `eclean.command.entity.self` | Запрос распределения сущностей в текущем мире |
| `eclean.command.entity.world` | Запрос распределения сущностей в указанном мире |
| `eclean.command.entity.chunk` | Запрос сведений о сущностях в указанном чанке |
| `eclean.command.players` | Просмотр координат игроков онлайн |
| `eclean.command.top.entity` | Просмотр рейтинга типов сущностей |
| `eclean.command.top.chunk` | Просмотр рейтинга чанков |
| `eclean.command.history` | Просмотр истории очистки |

### Меню, телепортация и корзина

| Узел права | Разрешённое действие |
| --- | --- |
| `eclean.command.show` | Открытие меню статистики плотных сущностей |
| `eclean.command.show.teleport` | Телепортация из меню плотных сущностей |
| `eclean.command.show.clean` | Удаление сущностей из меню плотных сущностей |
| `eclean.command.teleport` | Телепортация командой `/eclean tp` |
| `eclean.command.trash` | Родительское право: предоставляет `trash.open`, `trash.stats` |
| `eclean.command.trash.open` | Открытие общей корзины; устаревший псевдоним `eclean.trash` |
| `eclean.command.trash.stats` | Просмотр статистики корзины |
| `eclean.trash` | Устаревшее совместимое право, эквивалентно `eclean.command.trash.open` |
| `eclean.alerts` | Получение автоматических уведомлений плагина (оповещения о количестве сущностей и предупреждения о плотности) |

### Прочее

| Узел права | Разрешённое действие |
| --- | --- |
| `eclean.admin` | Устаревшее общее право администратора, предоставляет все возможности |
| `eclean.network.config` | Использование команд настройки прокси Velocity; консоль прокси доступна всегда |

Устаревшие псевдонимы по-прежнему поддерживаются, например `eclean.clean.*`, `eclean.stats`, `eclean.history` и др.; в новой конфигурации рекомендуется использовать только канонические узлы из таблицы выше.

## Различия платформ

- **Paper / Folia**: используются стандартные права Bukkit. Если плагин прав явно отзывает возможность (в том числе через её родительское право или совместимый псевдоним), запрет имеет приоритет над предоставлением через другие псевдонимы, родительские права или `eclean.admin`; отказ по умолчанию для неавторизованного не-OP игрока не мешает выдать ему отдельное листовое право.
- **Fabric**: по умолчанию требуется уровень OP 2; нативные идентификаторы прав заменяют первую точку на двоеточие, например `eclean:command.clean.all`, `eclean:admin`; совместимые псевдонимы преобразуются по тому же правилу.
- **NeoForge**: узлы прав через точку регистрируются в нативном PermissionAPI. Обработчик по умолчанию поддерживает уровень OP 2, а также предоставление через родительские узлы, совместимые псевдонимы и `eclean.admin`. Логическое значение, которое пользовательский обработчик прав возвращает для конкретной возможности, является окончательным; EClean не обходит `false` через собственный резервный механизм. В версиях 26.3 / 26.4 `permissionHandler` задаётся в `config/neoforge-synced.toml`; в 26.1.2 / 26.2 — в `<каталог мира>/serverconfig/neoforge-server.toml`.
- **Velocity**: `eclean.network.config` разрешает использовать команды настройки прокси; права серверов не предоставляют права прокси.

## Что делать, если права не действуют

1. Проверьте формат узла для платформы: в Paper / NeoForge — через точку, в Fabric — через двоеточие, в Velocity — права прокси.
2. Убедитесь, что право не отозвано явно (в Paper / Fabric запрет имеет приоритет над другими предоставлениями).
3. Проверьте, не забыты ли дополнительные права: для `--preview` нужно `clean.preview`; для меню статистики других миров — `stats.gui` + `stats.world`; для телепортации и удаления в меню — `show.teleport` и `show.clean`.
4. Если выдано родительское право, убедитесь, что оно действительно включает нужное дочернее право: например, `eclean.command.clean` не включает `clean.preview`.
5. После изменения в плагине прав убедитесь, что оно сохранено, и попросите игрока проверить снова; результат можно подтвердить списком автодополнения `/eclean` или командой проверки плагина прав.
6. Если в NeoForge используется пользовательский обработчик прав, убедитесь, что он возвращает `true` для этой возможности, а не только результат родительского узла.

## Далее

- Команды и аргументы: [Команды и меню](Commands.md)
- Поля конфигурации и примеры: [Настройка](Configuration.md)
- Плейсхолдеры: [Плейсхолдеры PlaceholderAPI](Placeholders.md)
