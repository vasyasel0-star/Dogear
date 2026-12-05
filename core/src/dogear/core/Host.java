package dogear.core;

/** Всё, что ядру нужно знать об игре. */
public interface Host {
    String tr(String key);
    /** Строка с текущими координатами или null, если игрока нет. */
    String position();
    String clipboard();
    void clipboard(String s);
}
