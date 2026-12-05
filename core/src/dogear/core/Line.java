package dogear.core;

public class Line {
    public String text = "";
    public boolean done;
    public int priority;   // 0 нет, 1 низкий, 2 средний, 3 высокий
    public int indent;     // 0..2

    public Line() {}
    public Line(String text) { this.text = text; }
}
