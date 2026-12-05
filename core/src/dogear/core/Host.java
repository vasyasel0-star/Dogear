package dogear.core;

/** Всё, что ядру нужно знать об игре. */
public interface Host {
    String tr(String key);
    /** Строка с текущими координатами или null, если игрока нет. */
    String position();
    String clipboard();
    void clipboard(String s);
    /** Название клавиши, назначенной на действие: open, hide, mark, quick, check. */
    String key(String action);
    /** Звук интерфейса: flip, open, tick, done. Громкость 0..1. */
    void sound(String name, float volume);
    /** Короткое сообщение над панелью предметов. */
    void message(String text);
}
