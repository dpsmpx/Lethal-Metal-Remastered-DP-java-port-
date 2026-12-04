package javax.microedition.lcdui;
public class Command {
    public static final int EXIT=7;
    private final int type;
    public Command(String label,int type,int priority){this.type=type;}
    public int getCommandType(){return type;}
}
