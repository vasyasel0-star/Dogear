"""Generates ru_ru.json and en_us.json from ONE table, so the two files never drift apart.

Usage: python3 tools/lang.py mc-1.20.1/resources/assets/dogear/lang [more dirs...]
Every row is  key: (Russian, English).  Placeholders {open} {quick} {check} {mark} {hide} are replaced
in the game by the key currently bound to that action.
"""
import json, sys

rows = {
 # notebooks and lines
 "new_note": ("Заметка", "Note"), "new": ("Новый", "New"),
 "tab_world": ("Этот мир", "This world"), "tab_global": ("Общие", "Global"),
 "empty": ("Нажми + Новый", "Press + New"), "undo": ("Вернуть", "Undo"),
 "collapse": ("Свернуть", "Collapse"), "close": ("Закрыть", "Close"), "resize": ("Тяни: размер", "Drag to resize"),
 "rename": ("Переименовать", "Rename"), "pin": ("Закрепить на экране", "Pin to screen"),
 "bookmark": ("Закладка (наверх)", "Bookmark"), "draft": ("Черновик", "Draft"), "color": ("Цвет", "Color"),
 "numbered": ("Нумерация пунктов", "Numbering"), "sort": ("Сортировать по приоритету", "Sort by priority"),
 "coords": ("Вставить координаты", "Insert position"), "delete": ("Удалить блокнот", "Delete note"),
 "priority": ("Приоритет", "Priority"), "delete_line": ("Удалить пункт", "Delete line"),
 "add_line": ("Новый пункт", "New line"), "smaller": ("Меньше", "Smaller"), "bigger": ("Больше", "Bigger"),
 "opacity": ("Прозрачность", "Opacity"), "unpin": ("Открепить", "Unpin"),
 "toggle_list": ("Список блокнотов", "Note list"), "menu": ("Меню", "Menu"),
 "pin_short": ("На экран", "Pin"), "unpin_short": ("Убрать", "Unpin"),
 "switch_tab": ("Мир / общие", "World / global"), "add_short": ("Пункт", "Line"),
 "placeholder": ("пиши тут...", "type here..."), "line_menu": ("Действия", "Actions"),
 "prio3": ("Срочно", "Urgent"), "prio2": ("Важно", "Important"), "prio1": ("Потом", "Later"), "prio0": ("Без метки", "No mark"),
 "indent_in": ("Сделать подпунктом", "Indent"), "indent_out": ("Убрать отступ", "Outdent"),
 "move_up": ("Выше", "Move up"), "move_down": ("Ниже", "Move down"), "copy": ("Копировать", "Copy"),
 "book_bigger": ("Книжка крупнее", "Bigger book"), "book_smaller": ("Книжка мельче", "Smaller book"),
 "open_in_book": ("Открыть в книжке", "Open in book"),
 "widget_hint": ("Тяни; ПКМ - меню; Ctrl+колесо - размер", "Drag; right-click menu; Ctrl+wheel size"),
 "marked": ("Координаты записаны", "Position saved"),
 # search
 "search": ("Поиск по всем блокнотам", "Search all notebooks"),
 "search_placeholder": ("Поиск по всем блокнотам...", "Search all notebooks..."),
 "search_help": ("Ищет по названиям и пунктам всех блокнотов: этого мира и общих. Enter открывает найденное, стрелки выбирают.",
                 "Searches titles and lines of every notebook: this world and the global ones. Enter opens the result, arrows pick."),
 "search_none": ("Ничего не найдено", "Nothing found"),
 "search_close": ("Закрыть поиск", "Close search"),
 "search_title_hit": ("(совпало название)", "(title match)"),
 # quick note and check key
 "quick_title": ("Быстрые заметки", "Quick notes"),
 "quick_label": ("Быстрая заметка", "Quick note"),
 "quick_placeholder": ("Напиши и нажми Enter...", "Type and press Enter..."),
 "quick_saved": ("Записано в", "Saved to"),
 "check_done": ("Отмечено", "Checked"), "check_undo": ("Снято", "Unchecked"),
 "check_none": ("Нечего отмечать (закрепи блокнот на экране)", "Nothing to check (pin a notebook to the screen)"),
 "undo_none": ("Нечего снимать", "Nothing to uncheck"),
 # settings
 "settings": ("Настройки", "Settings"), "settings_title": ("Dogear: настройки", "Dogear settings"),
 "set_cover": ("Цвет обложки", "Cover color"), "set_font": ("Размер шрифта", "Font size"),
 "set_opacity": ("Прозрачность виджетов", "Widget opacity"),
 "set_sounds": ("Звуки", "Sounds"), "set_volume": ("Громкость", "Volume"),
 "set_anim": ("Анимация страниц", "Page animation"), "set_tips": ("Показать подсказки", "Show tips again"),
 "on": ("Вкл", "On"), "off": ("Выкл", "Off"), "done": ("Готово", "Done"),
 # item goals
 "goal_held": ("Цель: предмет в руке", "Goal: item in hand"),
 "goal_more": ("Цель больше", "Goal up"), "goal_less": ("Цель меньше", "Goal down"),
 "goal_remove": ("Убрать цель", "Remove goal"),
 "goal_reached": ("Цель достигнута", "Goal reached"),
 "set_author": ("Автор: stx-mods", "Author: stx-mods"),
 # first-run tips
 "tour_title": ("Подсказка", "Tip"), "tour_next": ("Далее", "Next"), "tour_skip": ("Пропустить", "Skip"), "tour_done": ("Понятно", "Got it"),
 "tour_rmb": ("Правая кнопка мыши открывает меню: по пункту, по блокноту в списке и по виджету на экране.",
              "Right-click opens a menu: on a line, on a notebook in the list and on a widget on the screen."),
 "tour_wheel": ("Ctrl + колесо мыши над книжкой или виджетом меняет их размер. Можно и тянуть за уголок страницы.",
                "Ctrl + mouse wheel over the book or a widget changes its size. You can also drag the page corner."),
 "tour_pin": ("Кнопка «На экран» закрепляет блокнот виджетом. Его можно таскать за шапку.",
              "The Pin button puts a notebook on the screen as a widget. Drag it by its header."),
 "tour_search": ("Лупа в шапке книжки ищет сразу по всем блокнотам: и этого мира, и общим.",
                 "The magnifier in the book header searches all notebooks at once: this world and the global ones."),
 "tour_goals": ("Цели по предметам: возьми предмет в руку, ПКМ по пункту - «Цель: предмет в руке». Или впиши «@iron_ingot 64»: счётчик сам считает инвентарь и отметит пункт.",
                "Item goals: hold an item, right-click a line and pick \"Goal: item in hand\". Or type \"@iron_ingot 64\": the counter reads your inventory and ticks the line for you."),
 "tour_keys": ("Клавиши: {open} - книжка, {quick} - быстрая заметка, {check} - отметить следующий пункт на виджете (Shift - снять), {mark} - записать координаты.",
               "Keys: {open} opens the book, {quick} adds a quick note, {check} ticks the next item on a widget (Shift: untick), {mark} saves your coordinates."),
 "hud_hint": ("Dogear: {open} - блокнот, {quick} - быстрая заметка", "Dogear: {open} opens the notebook, {quick} adds a quick note"),
}
keys = {
 "key.categories.dogear": ("Dogear (блокнот)", "Dogear"),
 "key.dogear.open": ("Открыть книжку", "Open notebook"),
 "key.dogear.hide": ("Скрыть/показать виджеты", "Toggle widgets"),
 "key.dogear.mark": ("Записать координаты", "Save position"),
 "key.dogear.quick": ("Быстрая заметка", "Quick note"),
 "key.dogear.check": ("Отметить следующий пункт (Shift - снять)", "Check next item (Shift: uncheck)"),
}
for i, name in enumerate(("ru_ru", "en_us")):
    d = {"dogear." + k: v[i] for k, v in rows.items()}
    d.update({k: v[i] for k, v in keys.items()})
    for out in sys.argv[1:]:
        with open(f"{out}/{name}.json", "w", encoding="utf-8") as f:
            json.dump(d, f, ensure_ascii=False, indent=2)
            f.write("\n")
