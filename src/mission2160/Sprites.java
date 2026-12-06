package mission2160;

import javax.microedition.lcdui.*;

/**
 * Sprites pixel-art definis sous forme de chaines de caracteres.
 * Chaque caractere correspond a un index de la palette M2160.PAL.
 * ' ' = transparent, '.' = transparent aussi.
 */
final class Sprites {
    static final int W = 128;
    static final int H = 160;

    static final int[] PAL = new int[] {
        0xFF000000, // 0 noir
        0xFFFFFFFF, // 1 blanc
        0xFF909090, // 2 gris clair
        0xFF404040, // 3 gris fonce
        0xFFFF2020, // 4 rouge
        0xFF901010, // 5 rouge fonce
        0xFF20E020, // 6 vert
        0xFF108010, // 7 vert fonce
        0xFF4060FF, // 8 bleu
        0xFF203090, // 9 bleu fonce
        0xFFFFFF20, // 10 jaune
        0xFFFF9020, // 11 orange
        0xFF20FFFF, // 12 cyan
        0xFFFF40FF, // 13 magenta
        0xFFB08040, // 14 marron
        0xFF6080FF  // 15 bleu clair
    };

    // Vaisseau joueur 11x11
    static final String[] SHIP = {
        "     8     ",
        "     8     ",
        "    818    ",
        "    858    ",
        "   88588   ",
        "  8858885  ",
        " 888888888 ",
        "  8888888  ",
        "   8   8   ",
        "  4     4  ",
        "     4     "
    };

    // Variante touchee (rouge)
    static final String[] SHIP_HIT = {
        "     8     ",
        "     8     ",
        "    848    ",
        "    848    ",
        "   84548   ",
        "  8484484  ",
        " 848444848 ",
        "  8444448  ",
        "   4   4   ",
        "  4     4  ",
        "     4     "
    };

    // Drone ennemi 9x9 (rouge)
    static final String[] DRONE = {
        "    4    ",
        "   444   ",
        "  41114  ",
        " 41514  ",
        " 414414 ",
        "  4144  ",
        "  4 4   ",
        " 4    4 ",
        "        "
    };

    // Drone rapide (vert)
    static final String[] DRONE_FAST = {
        "    7    ",
        "   777   ",
        "  71117  ",
        " 71617  ",
        " 71717 ",
        "  1717  ",
        "  1 1   ",
        " 1    1 ",
        "        "
    };

    // Balles
    static final String[] BULLET = {
        "  8  ",
        " 8 8 ",
        "  8  ",
        "     ",
        "     "
    };

    static final String[] ESHOT = {
        "  4  ",
        " 4 4 ",
        "  4  "
    };

    // Bloc obstacle 8x8 (caisse)
    static final String[] BLOCK = {
        "23322332",
        "3eee3ee3",
        "3e111ee3".substring(0, 8),
        "3eee3ee3",
        "23322332",
        "3e111ee3".substring(0, 8),
        "3eee3ee3",
        "23322332"
    };

    // Bonus (etoile jaune)
    static final String[] BONUS = {
        "   a   ",
        "  aaa  ",
        " aaaaa ",
        "aa1aaaa",
        " aaaaa ",
        "  aaa  ",
        "   a   "
    };

    private Sprites() {}

    static int colorOf(char c) {
        if (c == ' ' || c == '.') return -1;
        if (c >= '0' && c <= '9') return PAL[c - '0'];
        if (c >= 'a' && c <= 'f') return PAL[10 + c - 'a'];
        return -1;
    }

    static Image makeImage(String[] art) {
        int h = art.length;
        int w = art[0].length();
        Image img = Image.createImage(w, h);
        Graphics g = img.getGraphics();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                char c = art[y].charAt(x);
                int col = colorOf(c);
                if (col >= 0) {
                    g.setColor(col);
                    g.fillRect(x, y, 1, 1);
                }
            }
        }
        return img;
    }

    static Image makeSolid(int w, int h, int color) {
        Image img = Image.createImage(w, h);
        Graphics g = img.getGraphics();
        g.setColor(color);
        g.fillRect(0, 0, w, h);
        return img;
    }
}
