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
