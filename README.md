<p align="center"><img src="src/client/resources/assets/tabnamedimmer/icon.png" width="96" alt="Список игроков с выделенной строкой"></p>

# TabLens

[![Minecraft Version](https://img.shields.io/badge/Minecraft-26.3-brightgreen?style=flat-square&logo=minecraft)](README.md)
[![Platform](https://img.shields.io/badge/Platform-Fabric-blue?style=flat-square&logo=fabric)](README.md)
[![Java Target](https://img.shields.io/badge/Java-25-orange?style=flat-square&logo=openjdk)](README.md)
[![Mod Version](https://img.shields.io/badge/Version-2.2.1-purple?style=flat-square)](README.md)
[![License](https://img.shields.io/badge/License-MIT-yellow?style=flat-square)](LICENSE)

При обновлении **TabLens** оставьте в папке модов только новый JAR. Группы и настройки сохраняются в `config/tab-name-dimmer.json`.

Нажмите **Insert** в игре или откройте настройки через Mod Menu. Справа появится панель, слева останется список. В разделе **Группы** щёлкайте по никам, чтобы добавить или убрать игроков. **Сохранить** применяет изменения, **Esc** закрывает боковую панель без сохранения.

**Tab** показывает всех игроков, которых сервер включил в список. Для длинных списков удерживайте **Tab** и нажимайте **←** или **→**. На панели предпросмотра работает и колесо мыши.

When updating TabLens, keep only the new JAR. Your profiles stay in the same configuration file. Press **Insert** to preview and edit the player list. Select a group and click names to toggle membership. Save to apply, or press **Esc** to discard changes in the side panel. Hold **Tab** and press **Left / Right** to page through the listed players.

**Руководство / User guide:** [Русский](docs/USER_GUIDE_RU.md) · [English](docs/USER_GUIDE_EN.md)

## TabLens в игре

Кадры из локального мира Minecraft 26.3 с тестовым списком на 130 игроков. В примерах показаны сортировка по должности и по группам.

![Список с короткими должностями, кланами и числовым пингом](docs/media/tablens/list.png)

![Новая боковая панель с открытым списком](docs/media/tablens/panel21.png)

Переключатель TabLens сразу показывает [стандартный таб Minecraft](docs/media/tablens/vanilla21.png). Нажмите на значение справа от настройки, чтобы выбрать вариант из списка.

[Палитра и пипетка](docs/media/tablens/palette21.png) · [Участники группы](docs/media/tablens/members21.png)

В разделе **Группы** выберите группу, затем **Ники → Градиент**. Нажмите на левый и правый образцы, чтобы задать начало и конец перехода. Кнопка **⇄** меняет цвета местами. Переход идёт по буквам каждого ника и отдельно по символам собственного тега. Для контура игрока используется первый цвет.

В разделе **Вид** выберите одну из шести тем. Верхний ползунок управляет непрозрачностью всего оформления. При 0% останутся текст и головы игроков. У фона, заголовка, чётных и нечётных строк и рамки есть свои цвета и ползунки. Рамка также задаёт цвет разделителей колонок. Для лучшей читаемости можно включить тень текста. Тема **Стандартная** возвращает исходное оформление.

[Градиент группы](docs/media/tablens/team22.png) · [Настройки темы «Слива»](docs/media/tablens/theme22.png)

Нажмите на образец цвета в разделе «Имена», «Группы» или «Вид». Выберите оттенок, введите HEX или нажмите «Пипетка» и укажите точку на игровом кадре слева. «Применить» возвращает в настройки. «Сохранить» записывает изменения.

[Вторая страница при GUI 320×240](docs/media/tablens/narrow.png) · [Режим с отдельным списком отслеживаемых игроков](docs/media/tablens/focus.png)

<!-- lts-field-kit-art:start -->

## Как это работает

Иллюстрации принципа работы, не скриншоты игры.

![Два выделенных участника заметны на фоне приглушённых строк.](docs/media/lts-field-kit/01.png)

*Добавьте друзей в группу и приглушите остальные имена. Так своих проще найти в длинном списке.*

![Сервер без профиля использует общие группы, другой загружает собственные.](docs/media/lts-field-kit/02.png)

*На серверах без своего профиля видны общие группы. Профиль сервера заменяет их своими.*

<!-- lts-field-kit-art:end -->

## Русский

### Что это

`TabLens` (mod id `tabnamedimmer`) — клиентский Fabric-мод для Minecraft 26.3, настраивающий отображение игроков в списке Tab и на HUD: группы (друзья, соклановцы, враги, модераторы), затемнение незнакомцев, фильтрация списка и подсветка силуэтов в мире.

### Возможности

- **Группировка игроков** по категориям с отдельными цветами и приоритетами;
- **Затемнение**: приглушает яркость имён игроков не из вашего списка отслеживания;
- **3 режима отображения**: плавная сортировка Tab, фильтр только отслеживаемых игроков и отдельный настраиваемый HUD;
- **Подсветка силуэтов в мире**: цветное свечение соклановцев/союзников в пределах видимости;
- **Разделение по серверам**: индивидуальные списки групп для каждого сервера и глобальный список друзей;
- **Уведомления**: полные или краткие `[+]/[-]`, раздельно включаемые звуки входа/выхода;
- **AFK-фильтр**: серверные AFK-маркеры можно оставить, переместить в конец списка или скрыть (ваниль показывает не более 80 записей, поэтому режим «В конец» при большом онлайне отдаёт видимые места активным игрокам);
- **Маски ников**: `Clan_*` (любой текст) и `Bot?` (один символ) добавляют в группу всех подходящих игроков;
- ограниченная карта сущностей против утечек памяти; без дискового I/O в тике и рендере — изменения файла конфига отслеживаются в фоновом потоке, render-пути читают готовый снимок и индекс совпадений; атомарное сохранение с резервной копией `.bak`, которая восстанавливается и при повреждении, и при удалении основного файла.

### Управление

| Действие | Клавиша по умолчанию | Переназначение |
|---|---|---|
| Активировать TabLens | удержание `Shift` (режим настраивается); назначаемая клавиша — `Left Alt` | Настройки → Управление → TabLens |

Режим активации (удержание `Shift`, удержание клавиши или переключение) выбирается в настройках. Дополнительные параметры доступны через **Insert → Список → Ещё настройки**.

### Группы

- Если игрок подходит под несколько включённых групп, действует группа с наибольшим приоритетом; при равном приоритете — та, что выше в списке. Порядок меняется кнопками «Выше»/«Ниже», приоритет — кнопками `-`/`+` (с `Shift` шаг 10, щелчок по значению сбрасывает на 0).
- Кнопки `<`/`>` переключают группы, «Дублировать» копирует группу вместе с участниками, удаление группы и серверного профиля требует повторного нажатия.
- «Редактируется: Глобальные группы / Группы этого сервера» выбирает, что вы правите. Строка под заголовком показывает, что действует на текущем сервере: собственные группы сервера полностью заменяют глобальные. Неизменённая копия, созданная переключением, удаляется при выходе.
- В списке участников есть поиск, сортировка по алфавиту с удалением повторов и очистка списка; в «Игроках онлайн» видно, в какой группе уже состоит игрок.
- Изменения применяются кнопкой «Сохранить» на главном экране (там же видна пометка о несохранённых изменениях) или сразу через `Ctrl+S` во вложенных экранах.

### Настройки

Дополнительные параметры доступны через **Insert → Список → Ещё настройки** (цвета, группы, режимы, HUD, уведомления). Файл `config/tab-name-dimmer.json` (`schemaVersion` 2), атомарная запись с защитой от повреждений; изменения файла, сделанные вручную, подхватываются примерно через секунду:

```json
{
  "schemaVersion": 2,
  "enabled": true,
  "dimOpacity": 0.3,
  "displayMode": "ANIMATED_SORT",
  "activationMode": "HOLD_SHIFT",
  "afkHandlingMode": "MOVE_TO_END",
  "globalProfile": {
    "name": "Global",
    "groups": [
      { "name": "Friends", "color": 5635925, "priority": 10, "enabled": true, "members": ["PlayerName", "Clan_*"] }
    ]
  }
}
```

### Установка

1. **Fabric Loader** `0.19.3+` и **Fabric API** `0.161.0+26.3`.
2. Скопируйте `tablens-2.2.1.jar` из `build/libs/` в папку `mods/`.
3. **Mod Menu** `21.0.0` — опционально, открывает экран настроек.

**Требования:** Minecraft `26.3` · Java `25` · только клиент.

### Сборка

```powershell
.\gradlew.bat clean build
```

Готовый JAR: `build/libs/tablens-2.2.1.jar`.

---

## English

### What It Is

`TabLens` (mod id `tabnamedimmer`) is a client-side Fabric mod for Minecraft 26.3 that configures how players appear in the Tab list and HUD: groups (allies, clanmates, rivals, staff), dimming of strangers, list filtering, and world outlines.

### Features

- **Player grouping** into categories with colors and priorities;
- **Dimming**: softens the names of players not on your tracking list;
- **3 display modes**: animated Tab sorting, tracked-player filtering, and a separate configurable HUD;
- **World outlines**: color-coded glow on clanmates/allies within line of sight;
- **Server isolation**: dedicated group lists per server plus a global friends list;
- **Notifications**: full or compact `[+]/[-]` messages with independently toggled join/leave sounds;
- **AFK handling**: keep server-marked AFK players in place, move them to the end, or hide them (vanilla shows at most 80 rows, so "move to end" hands visible slots to active players on a busy server);
- **Name masks**: `Clan_*` (any text) and `Bot?` (one character) add every matching player to the group;
- a bounded entity map against memory leaks; no disk I/O on the tick or render paths — config file changes are watched on a background thread and render reads a prepared snapshot and match index; atomic saves with a `.bak` copy that is restored when the main file is corrupt or missing.

### Controls

| Action | Default key | Rebind |
|---|---|---|
| Activate TabLens | hold `Shift` (mode configurable); assignable key is `Left Alt` | Options → Controls → TabLens |

The activation mode (hold `Shift`, hold key, or toggle) is chosen in settings. Open advanced settings with **Insert → Layout → Advanced**.

### Groups

- When a player matches several enabled groups, the highest priority wins; on equal priority the group higher in the list wins. Reorder with Move up/Move down and change priority with `-`/`+` (`Shift` steps by 10, clicking the value resets it to 0).
- `<`/`>` switch groups, Duplicate copies a group with its members, and deleting a group or a server profile needs a second click.
- "Editing: Global groups / This server's groups" selects what you edit. The line under the title shows what applies on the current server: a server's own groups fully replace the global ones. An unchanged copy created by switching is discarded on exit.
- The member list has search, A-Z sorting with duplicate removal, and a clear action; Online players shows which group a player is already in.
- Changes apply with Save on the main screen (which also flags unsaved changes) or immediately with `Ctrl+S` in the nested screens.

### Configuration

Open advanced settings with **Insert → Layout → Advanced** (colors, groups, modes, HUD, notifications). `config/tab-name-dimmer.json` (`schemaVersion` 2), atomic corruption-safe write; manual edits are picked up within about a second — see the JSON above.

### Installation

1. **Fabric Loader** `0.19.3+` and **Fabric API** `0.161.0+26.3`.
2. Copy `tablens-2.2.1.jar` from `build/libs/` into `mods/`.
3. **Mod Menu** `21.0.0` — optional, opens the settings screen.

**Requirements:** Minecraft `26.3` · Java `25` · client-only.

### Building

```powershell
.\gradlew.bat clean build
```

Output JAR: `build/libs/tablens-2.2.1.jar`.

## Лицензия / License

[MIT](LICENSE). Developed by LTS_Server.
