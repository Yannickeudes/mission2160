package mission2160;

import javax.microedition.midlet.*;
import javax.microedition.lcdui.Display;

public class Mission2160MIDlet extends MIDlet {
    private GameCanvas canvas;

    public void startApp() {
        if (canvas == null) {
            canvas = new GameCanvas(this);
            Display.getDisplay(this).setCurrent(canvas);
            canvas.start();
        } else {
            canvas.resume();
        }
    }

    public void pauseApp() {
        canvas.pause();
    }

    public void destroyApp(boolean unconditional) {
        canvas.stop();
        notifyDestroyed();
    }
}
