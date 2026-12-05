import json, sys
rows = {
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
}
keys = {"key.categories.dogear": ("Dogear (блокнот)", "Dogear"),
 "key.dogear.open": ("Открыть книжку", "Open notebook"),
 "key.dogear.hide": ("Скрыть/показать виджеты", "Toggle widgets"),
 "key.dogear.mark": ("Записать координаты", "Save position")}
for i, name in enumerate(("ru_ru", "en_us")):
    d = {"dogear." + k: v[i] for k, v in rows.items()}
    d.update({k: v[i] for k, v in keys.items()})
    with open(f"{sys.argv[1]}/{name}.json", "w", encoding="utf-8") as f:
        json.dump(d, f, ensure_ascii=False, indent=2)
