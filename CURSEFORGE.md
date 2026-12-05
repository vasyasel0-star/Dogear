# Dogear — описание для CurseForge

Иконка проекта: `curseforge/icon.png` (512×512). Копия поменьше: `curseforge/icon-256.png`.
Внутри мода иконка лежит как `mc-1.20.1/resources/logo.png`, автор `stx-mods` прописан в `mods.toml` и `fabric.mod.json`.

## Название
Dogear

## Краткое описание (Summary, до 250 символов)
A beautiful in-game notebook: checklists, item goals that count your inventory, one-key quick notes, search, widgets on screen. Client-side. By stx-mods.

## Категории и теги
Основная: **Utility & QoL** (или Miscellaneous). Дополнительно: Cosmetic, Server Utility не нужен. Теги: notes, notebook, todo, checklist, hud, client-side, quality of life.

## Версии
Minecraft 1.20.1 · Forge 47+ (jar `dogear-forge-1.20.1`) · Fabric (jar `dogear-fabric-1.20.1`, нужен Fabric API). Только клиент: на сервер ставить не нужно. Языки: English, Русский.

## Описание (вставляй в редактор CurseForge, режим Source/HTML)

```html
<p align="center"><img src="PUT_ICON_LINK_HERE" width="160" alt="Dogear"></p>
<h1 align="center">Dogear</h1>
<p align="center"><b>A beautiful in-game notebook.</b><br>Checklists · item goals · quick notes · search · widgets on screen</p>
<p align="center"><i>Client-side · Forge &amp; Fabric 1.20.1 · English and Russian · by stx-mods</i></p>

<h2>What is Dogear?</h2>
<p>Dogear is a leather-bound notebook that lives in your game. Write down base coordinates, build plans and shopping lists, tick things off, and pin any notebook to the screen as a small widget so it stays with you while you play. No server install, no items, no crafting.</p>

<h2>Features</h2>
<ul>
<li><b>Item goals.</b> Hold an item, right-click a line and pick "Goal: item in hand", or just type <code>@iron_ingot 64</code>. Dogear counts your inventory, shows <code>37/64</code> with a progress bar and ticks the line when you are done.</li>
<li><b>Quick note.</b> One key (J), a tiny field, type, press Enter and run on. Everything lands in a "Quick notes" notebook.</li>
<li><b>Tick without opening the book.</b> One key (V) ticks the next item on a pinned widget, Shift+V takes it back.</li>
<li><b>Search all notebooks.</b> Click the little magnifier on the cover: it searches titles and lines of every notebook, this world and global ones.</li>
<li><b>Widgets on screen.</b> Pin a notebook, drag it, resize it with Ctrl + mouse wheel, change its opacity, collapse it.</li>
<li><b>Checklists done right.</b> Sub-items, numbering, priorities (urgent / important / later), sorting by priority, drafts, bookmarks, coloured tabs, undo for deleted notes and lines.</li>
<li><b>Coordinates in one key.</b> B saves your position (with the dimension) into a notebook.</li>
<li><b>Per world, per server or global.</b> Each singleplayer world and each server has its own notebooks; global ones follow you everywhere.</li>
<li><b>Settings.</b> Cover colour, font size, widget opacity, sounds and volume, page animation. Open them from the book header or from the Mods screen.</li>
<li><b>Polish.</b> Page-turn sound and animation, first-launch tips so you find the right mouse button and Ctrl + wheel at once, everything translated to English and Russian.</li>
</ul>

<h2>Controls (all rebindable)</h2>
<table>
<tr><td><b>N</b></td><td>Open the notebook (or the book icon in the pause menu)</td></tr>
<tr><td><b>J</b></td><td>Quick note</td></tr>
<tr><td><b>V</b> / <b>Shift+V</b></td><td>Tick the next item on a widget / untick the last one</td></tr>
<tr><td><b>B</b></td><td>Save your coordinates</td></tr>
<tr><td><b>H</b></td><td>Show or hide widgets</td></tr>
<tr><td>Right-click</td><td>Menu on a line, a notebook or a widget</td></tr>
<tr><td>Ctrl + wheel</td><td>Resize the book or a widget</td></tr>
</table>

<h2>Where are my notes?</h2>
<p>Plain JSON files, easy to back up: <code>saves/&lt;world&gt;/dogear/notes.json</code> for singleplayer, <code>config/dogear/servers/&lt;address&gt;.json</code> for servers, <code>config/dogear/global.json</code> for global notebooks. Settings are in <code>config/dogear/settings.json</code>. Dogear keeps a <code>.bak</code> copy and never overwrites a broken file.</p>

<h2>FAQ</h2>
<p><b>Do I need it on the server?</b> No, Dogear is client-side only.<br>
<b>Does it count items in chests?</b> No, only your inventory and off-hand.<br>
<b>Can I use it in a modpack?</b> Ask the author first (see the licence on the files page).<br>
<b>Other versions?</b> A port to newer Minecraft versions is planned.</p>

<p>Made by <b>stx-mods</b>. Bug reports and ideas are welcome in the comments.</p>
```

## Описание по-русски (для второго блока / комментария)

**Dogear — красивый блокнот прямо в игре.** Списки дел, цели по предметам с автоподсчётом инвентаря, быстрая заметка одной клавишей, поиск по всем блокнотам и виджеты на экране. Только клиент, ставить на сервер не нужно.

- **Цели по предметам:** возьми предмет в руку, ПКМ по пункту → «Цель: предмет в руке», или впиши `@iron_ingot 64`. Мод считает инвентарь, показывает `37/64` и полоску, а когда цель собрана, сам ставит галочку.
- **Быстрая заметка:** J → поле → Enter.
- **Галочка без книжки:** V отмечает следующий пункт на виджете, Shift+V снимает.
- **Поиск:** маленькая лупа на обложке ищет по всем блокнотам мира и общим.
- **Виджеты:** закрепи блокнот на экране, таскай, меняй размер Ctrl + колесо, настраивай прозрачность.
- **Списки:** подпункты, нумерация, приоритеты, сортировка, черновики, закладки, цвета, отмена удаления.
- **Настройки:** цвет обложки, шрифт, прозрачность, звуки, анимация. Открываются из книжки и из списка модов.
- Автор: **stx-mods**.

## Список изменений (Changelog для файла 1.4.0)
- New: item goals (`@item amount`, "Goal: item in hand"), counted from the inventory, auto-ticked, with progress bar and sound.
- New: search across all notebooks (magnifier in the book header).
- New: quick note key (J) and "tick next item" key (V, Shift+V to undo).
- New: settings window (cover colour, font size, widget opacity, sounds, page animation), also reachable from the Mods screen.
- New: first-launch tips, page-turn sound and animation.
- New: full English and Russian translation.
- New: mod icon, author credit.

## Что сделать перед публикацией
1. Сделать 4–6 настоящих скриншотов из игры: книжка с целями и полоской, виджеты на экране, быстрая заметка, поиск, окно настроек. Мои тестовые картинки рисует не шрифт Minecraft, их для страницы лучше не брать.
2. Залить иконку `curseforge/icon.png` как логотип проекта.
3. Загрузить jar из Actions (`dogear-forge-1.20.1`, `dogear-fabric-1.20.1`), поставить отметки Forge / Fabric и Java 17.
4. Лицензию в `mods.toml` сейчас стоит «All Rights Reserved», при желании поменять на MIT и т.п.
